package com.libraryos.inventory.service;

import com.libraryos.catalog.repository.BookEditionRepository;
import com.libraryos.inventory.domain.*;
import com.libraryos.inventory.repository.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.MoneyUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class InventoryService {

    private final BookCopyRepository copyRepository;
    private final CopyStateHistoryRepository historyRepository;
    private final CopyStateMachine stateMachine;
    private final ShelfRepository shelfRepository;
    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderItemRepository poItemRepository;
    private final AcquisitionRepository acquisitionRepository;
    private final BookTransferRepository transferRepository;
    private final InventoryAuditRepository auditRepository;
    private final InventoryAuditItemRepository auditItemRepository;
    private final BookEditionRepository editionRepository;
    private final AuditService auditService;

    public InventoryService(
            BookCopyRepository copyRepository,
            CopyStateHistoryRepository historyRepository,
            CopyStateMachine stateMachine,
            ShelfRepository shelfRepository,
            SupplierRepository supplierRepository,
            PurchaseOrderRepository poRepository,
            PurchaseOrderItemRepository poItemRepository,
            AcquisitionRepository acquisitionRepository,
            BookTransferRepository transferRepository,
            InventoryAuditRepository auditRepository,
            InventoryAuditItemRepository auditItemRepository,
            BookEditionRepository editionRepository,
            AuditService auditService
    ) {
        this.copyRepository = copyRepository;
        this.historyRepository = historyRepository;
        this.stateMachine = stateMachine;
        this.shelfRepository = shelfRepository;
        this.supplierRepository = supplierRepository;
        this.poRepository = poRepository;
        this.poItemRepository = poItemRepository;
        this.acquisitionRepository = acquisitionRepository;
        this.transferRepository = transferRepository;
        this.auditRepository = auditRepository;
        this.auditItemRepository = auditItemRepository;
        this.editionRepository = editionRepository;
        this.auditService = auditService;
    }

    public record CreateCopyCommand(
            UUID editionId, UUID branchId, UUID shelfId, UUID supplierId,
            String accessionNumber, String barcode, String condition,
            LocalDate acquisitionDate, BigDecimal acquisitionCost, String acquisitionSource, String notes
    ) {}

    public record PoItemCommand(String titleText, String isbn13, int quantity, BigDecimal unitPrice) {}

    @Transactional(readOnly = true)
    public Page<BookCopy> searchCopies(UUID branchId, String status, Pageable pageable) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        return copyRepository.searchCopies(actor.getInstitutionId(), branchId, status, pageable);
    }

    @Transactional
    public BookCopy createCopy(CreateCopyCommand cmd) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        editionRepository.findById(cmd.editionId())
                .orElseThrow(() -> new ResourceNotFoundException("Book edition not found"));

        String acc = (cmd.accessionNumber() != null && !cmd.accessionNumber().isBlank())
                ? cmd.accessionNumber().trim().toUpperCase()
                : "ACC-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        if (copyRepository.existsByInstitutionIdAndAccessionNumber(actor.getInstitutionId(), acc)) {
            throw new ConflictException("DUPLICATE_ACCESSION", "Accession number already exists: " + acc);
        }

        String bc = (cmd.barcode() != null && !cmd.barcode().isBlank()) ? cmd.barcode().trim().toUpperCase() : acc;
        BookCopy copy = new BookCopy();
        copy.setInstitutionId(actor.getInstitutionId());
        copy.setEditionId(cmd.editionId());
        copy.setBranchId(cmd.branchId() != null ? cmd.branchId() : actor.getBranchId());
        copy.setShelfId(cmd.shelfId());
        copy.setSupplierId(cmd.supplierId());
        copy.setAccessionNumber(acc);
        copy.setBarcode(bc);
        copy.setQrCode("COPY:" + acc);
        copy.setStatus("AVAILABLE");
        copy.setPhysicalCondition(cmd.condition() != null ? cmd.condition().toUpperCase() : "GOOD");
        copy.setAcquisitionDate(cmd.acquisitionDate() != null ? cmd.acquisitionDate() : LocalDate.now());
        copy.setAcquisitionCost(MoneyUtils.scale(cmd.acquisitionCost()));
        copy.setAcquisitionSource(cmd.acquisitionSource() != null ? cmd.acquisitionSource().toUpperCase() : "PURCHASE");
        copy.setNotes(cmd.notes());
        BookCopy saved = copyRepository.save(copy);

        recordHistory(saved.getId(), null, "AVAILABLE", "Initial copy registration", actor.getUserId());
        auditService.log("COPY_CREATED", "BOOK_COPY", saved.getId().toString(), Map.of("accession", acc));
        return saved;
    }

    @Transactional
    public BookCopy transitionState(UUID copyId, String toStatus, String condition, String reason) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        BookCopy copy = copyRepository.findByIdForUpdate(copyId)
                .orElseThrow(() -> new ResourceNotFoundException("Copy not found"));
        SecurityUtils.assertInstitutionAccess(copy.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(copy.getBranchId());

        String normalizedTarget = toStatus.trim().toUpperCase();
        stateMachine.validateTransition(copy.getStatus(), normalizedTarget);

        String prev = copy.getStatus();
        copy.setStatus(normalizedTarget);
        if (condition != null && !condition.isBlank()) {
            copy.setPhysicalCondition(condition.trim().toUpperCase());
        }
        copy.setUpdatedAt(Instant.now());
        BookCopy saved = copyRepository.save(copy);

        recordHistory(copyId, prev, normalizedTarget, reason, actor.getUserId());
        auditService.log("COPY_STATE_CHANGED", "BOOK_COPY", copyId.toString(),
                Map.of("from", prev, "to", normalizedTarget, "reason", String.valueOf(reason)));
        return saved;
    }

    @Transactional
    public void recordHistory(UUID copyId, String fromStatus, String toStatus, String reason, UUID changedBy) {
        CopyStateHistory h = new CopyStateHistory();
        h.setCopyId(copyId);
        h.setFromStatus(fromStatus);
        h.setToStatus(toStatus);
        h.setReason(reason);
        h.setChangedBy(changedBy);
        historyRepository.save(h);
    }

    @Transactional
    public BookTransfer initiateTransfer(UUID copyId, UUID toBranchId, String notes) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        BookCopy copy = copyRepository.findByIdForUpdate(copyId)
                .orElseThrow(() -> new ResourceNotFoundException("Copy not found"));
        SecurityUtils.assertInstitutionAccess(copy.getInstitutionId());
        if (copy.getBranchId().equals(toBranchId)) {
            throw new ConflictException("SAME_BRANCH_TRANSFER", "Source and destination branch must differ.");
        }
        stateMachine.validateTransition(copy.getStatus(), "IN_TRANSIT");
        String prev = copy.getStatus();
        copy.setStatus("IN_TRANSIT");
        copy.setUpdatedAt(Instant.now());
        copyRepository.save(copy);
        recordHistory(copyId, prev, "IN_TRANSIT", "Transfer initiated to branch " + toBranchId, actor.getUserId());

        BookTransfer transfer = new BookTransfer();
        transfer.setInstitutionId(actor.getInstitutionId());
        transfer.setCopyId(copyId);
        transfer.setFromBranchId(copy.getBranchId());
        transfer.setToBranchId(toBranchId);
        transfer.setStatus("IN_TRANSIT");
        transfer.setInitiatedBy(actor.getUserId());
        transfer.setNotes(notes);
        BookTransfer saved = transferRepository.save(transfer);
        auditService.log("TRANSFER_INITIATED", "BOOK_TRANSFER", saved.getId().toString(), Map.of("copyId", copyId.toString()));
        return saved;
    }

    @Transactional
    public BookTransfer completeTransfer(UUID transferId, UUID destinationShelfId) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        BookTransfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found"));
        SecurityUtils.assertInstitutionAccess(transfer.getInstitutionId());
        if (!"IN_TRANSIT".equals(transfer.getStatus())) {
            throw new ConflictException("TRANSFER_NOT_IN_TRANSIT", "Transfer is already " + transfer.getStatus());
        }

        BookCopy copy = copyRepository.findByIdForUpdate(transfer.getCopyId())
                .orElseThrow(() -> new ResourceNotFoundException("Copy not found"));
        copy.setBranchId(transfer.getToBranchId());
        copy.setShelfId(destinationShelfId);
        copy.setStatus("AVAILABLE");
        copy.setUpdatedAt(Instant.now());
        copyRepository.save(copy);
        recordHistory(copy.getId(), "IN_TRANSIT", "AVAILABLE", "Transfer received at destination branch", actor.getUserId());

        transfer.setStatus("COMPLETED");
        transfer.setReceivedBy(actor.getUserId());
        transfer.setCompletedAt(Instant.now());
        BookTransfer saved = transferRepository.save(transfer);
        auditService.log("TRANSFER_COMPLETED", "BOOK_TRANSFER", saved.getId().toString(), Map.of());
        return saved;
    }

    @Transactional
    public InventoryAudit startAudit(UUID branchId, String auditName) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        UUID targetBranch = branchId != null ? branchId : actor.getBranchId();
        List<BookCopy> branchCopies = copyRepository.searchCopies(actor.getInstitutionId(), targetBranch, null,
                Pageable.ofSize(5000)).getContent().stream()
                .filter(c -> !"WITHDRAWN".equals(c.getStatus()))
                .toList();

        InventoryAudit audit = new InventoryAudit();
        audit.setInstitutionId(actor.getInstitutionId());
        audit.setBranchId(targetBranch);
        audit.setAuditName(auditName);
        audit.setStartedBy(actor.getUserId());
        audit.setTotalExpected(branchCopies.size());
        InventoryAudit saved = auditRepository.save(audit);

        List<InventoryAuditItem> items = branchCopies.stream().map(c -> {
            InventoryAuditItem item = new InventoryAuditItem();
            item.setAuditId(saved.getId());
            item.setCopyId(c.getId());
            item.setExpectedStatus(c.getStatus());
            item.setFound("ISSUED".equals(c.getStatus())); // Issued copies are accounted for via active loan
            return item;
        }).toList();
        auditItemRepository.saveAll(items);
        return saved;
    }

    @Transactional
    public InventoryAuditItem scanAuditCopy(UUID auditId, String code, String observedCondition) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        InventoryAudit audit = auditRepository.findById(auditId)
                .orElseThrow(() -> new ResourceNotFoundException("Audit not found"));
        SecurityUtils.assertInstitutionAccess(audit.getInstitutionId());

        BookCopy copy = copyRepository.findByCodeForUpdate(actor.getInstitutionId(), code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Copy not found for code: " + code));

        InventoryAuditItem item = auditItemRepository.findByAuditIdAndCopyId(auditId, copy.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Copy does not belong to this branch audit."));
        item.setFound(true);
        item.setObservedCondition(observedCondition);
        item.setScannedAt(Instant.now());
        InventoryAuditItem savedItem = auditItemRepository.save(item);

        List<InventoryAuditItem> all = auditItemRepository.findByAuditId(auditId);
        int verified = (int) all.stream().filter(InventoryAuditItem::isFound).count();
        audit.setTotalVerified(verified);
        audit.setTotalMissing(all.size() - verified);
        auditRepository.save(audit);
        return savedItem;
    }

    @Transactional
    public InventoryAudit completeAudit(UUID auditId, boolean markMissingAsLost) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        InventoryAudit audit = auditRepository.findById(auditId)
                .orElseThrow(() -> new ResourceNotFoundException("Audit not found"));
        SecurityUtils.assertInstitutionAccess(audit.getInstitutionId());

        List<InventoryAuditItem> all = auditItemRepository.findByAuditId(auditId);
        List<InventoryAuditItem> missing = all.stream().filter(i -> !i.isFound()).toList();
        if (markMissingAsLost) {
            for (InventoryAuditItem m : missing) {
                BookCopy c = copyRepository.findByIdForUpdate(m.getCopyId()).orElse(null);
                if (c != null && "AVAILABLE".equals(c.getStatus())) {
                    c.setStatus("LOST");
                    c.setUpdatedAt(Instant.now());
                    copyRepository.save(c);
                    recordHistory(c.getId(), "AVAILABLE", "LOST", "Flagged missing during audit " + audit.getAuditName(), actor.getUserId());
                }
            }
        }
        audit.setTotalVerified(all.size() - missing.size());
        audit.setTotalMissing(missing.size());
        audit.setStatus("COMPLETED");
        audit.setCompletedBy(actor.getUserId());
        audit.setCompletedAt(Instant.now());
        return auditRepository.save(audit);
    }

    @Transactional
    public PurchaseOrder createPurchaseOrder(UUID branchId, UUID supplierId, List<PoItemCommand> items) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
        SecurityUtils.assertInstitutionAccess(supplier.getInstitutionId());

        BigDecimal total = items.stream()
                .map(i -> MoneyUtils.scale(i.unitPrice()).multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(MoneyUtils.zero(), BigDecimal::add);

        PurchaseOrder po = new PurchaseOrder();
        po.setInstitutionId(actor.getInstitutionId());
        po.setBranchId(branchId != null ? branchId : actor.getBranchId());
        po.setSupplierId(supplierId);
        po.setPoNumber("PO-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        po.setStatus("APPROVED");
        po.setTotalAmount(total);
        po.setRequestedBy(actor.getUserId());
        po.setApprovedBy(actor.getUserId());
        po.setOrderedAt(Instant.now());
        PurchaseOrder saved = poRepository.save(po);

        for (PoItemCommand item : items) {
            PurchaseOrderItem poi = new PurchaseOrderItem();
            poi.setPurchaseOrderId(saved.getId());
            poi.setTitleText(item.titleText());
            poi.setIsbn13(item.isbn13());
            poi.setQuantity(item.quantity());
            poi.setUnitPrice(MoneyUtils.scale(item.unitPrice()));
            poItemRepository.save(poi);
        }
        auditService.log("PO_CREATED", "PURCHASE_ORDER", saved.getId().toString(), Map.of("poNumber", saved.getPoNumber()));
        return saved;
    }

    @Transactional
    public Acquisition recordAcquisition(UUID branchId, UUID purchaseOrderId, String type, String donorName, UUID titleId, int quantity, BigDecimal totalCost) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Acquisition acq = new Acquisition();
        acq.setInstitutionId(actor.getInstitutionId());
        acq.setBranchId(branchId != null ? branchId : actor.getBranchId());
        acq.setPurchaseOrderId(purchaseOrderId);
        acq.setAcquisitionType(type != null ? type.toUpperCase() : "PURCHASE");
        acq.setDonorName(donorName);
        acq.setTitleId(titleId);
        acq.setQuantity(quantity);
        acq.setTotalCost(MoneyUtils.scale(totalCost));
        acq.setRecordedBy(actor.getUserId());
        return acquisitionRepository.save(acq);
    }
}
