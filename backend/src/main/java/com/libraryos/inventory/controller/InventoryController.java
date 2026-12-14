package com.libraryos.inventory.controller;

import com.libraryos.inventory.domain.*;
import com.libraryos.inventory.repository.*;
import com.libraryos.inventory.service.InventoryService;
import com.libraryos.inventory.service.InventoryService.*;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class InventoryController {

    private final InventoryService inventoryService;
    private final BookCopyRepository copyRepository;
    private final CopyStateHistoryRepository historyRepository;
    private final ShelfRepository shelfRepository;
    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderItemRepository poItemRepository;
    private final AcquisitionRepository acquisitionRepository;
    private final BookTransferRepository transferRepository;
    private final InventoryAuditRepository auditRepository;
    private final InventoryAuditItemRepository auditItemRepository;

    public InventoryController(
            InventoryService inventoryService,
            BookCopyRepository copyRepository,
            CopyStateHistoryRepository historyRepository,
            ShelfRepository shelfRepository,
            SupplierRepository supplierRepository,
            PurchaseOrderRepository poRepository,
            PurchaseOrderItemRepository poItemRepository,
            AcquisitionRepository acquisitionRepository,
            BookTransferRepository transferRepository,
            InventoryAuditRepository auditRepository,
            InventoryAuditItemRepository auditItemRepository
    ) {
        this.inventoryService = inventoryService;
        this.copyRepository = copyRepository;
        this.historyRepository = historyRepository;
        this.shelfRepository = shelfRepository;
        this.supplierRepository = supplierRepository;
        this.poRepository = poRepository;
        this.poItemRepository = poItemRepository;
        this.acquisitionRepository = acquisitionRepository;
        this.transferRepository = transferRepository;
        this.auditRepository = auditRepository;
        this.auditItemRepository = auditItemRepository;
    }

    public record CreateCopyRequest(
            @NotNull UUID editionId, UUID branchId, UUID shelfId, UUID supplierId,
            String accessionNumber, String barcode, String condition,
            LocalDate acquisitionDate, BigDecimal acquisitionCost, String acquisitionSource, String notes
    ) {}
    public record TransitionRequest(@NotBlank String status, String condition, String reason) {}
    public record ShelfRequest(@NotNull UUID branchId, @NotBlank String rackCode, @NotBlank String shelfCode, String floorLabel, String description) {}
    public record SupplierRequest(@NotBlank String name, String contactName, String email, String phone, String address, String gstNumber) {}
    public record TransferRequest(@NotNull UUID copyId, @NotNull UUID toBranchId, String notes) {}
    public record CompleteTransferRequest(UUID destinationShelfId) {}
    public record StartAuditRequest(UUID branchId, @NotBlank String auditName) {}
    public record ScanAuditRequest(@NotBlank String code, String observedCondition) {}
    public record CompleteAuditRequest(boolean markMissingAsLost) {}
    public record CreatePoRequest(UUID branchId, @NotNull UUID supplierId, @NotEmpty List<PoItemCommand> items) {}
    public record AcquisitionRequest(UUID branchId, UUID purchaseOrderId, String acquisitionType, String donorName, UUID titleId, int quantity, BigDecimal totalCost) {}

    @GetMapping("/copies")
    @PreAuthorize("hasAnyAuthority('CATALOG_READ', 'INVENTORY_MANAGE')")
    public Page<BookCopy> listCopies(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return inventoryService.searchCopies(branchId, status, PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/copies/by-code/{code}")
    @PreAuthorize("hasAnyAuthority('CIRCULATION_ISSUE', 'CIRCULATION_RETURN', 'INVENTORY_MANAGE')")
    public BookCopy findByCode(@PathVariable String code) {
        var actor = SecurityUtils.requirePrincipal();
        return copyRepository.findByInstitutionIdAndAccessionNumber(actor.getInstitutionId(), code.trim())
                .or(() -> copyRepository.findByInstitutionIdAndBarcode(actor.getInstitutionId(), code.trim()))
                .orElseThrow(() -> new ResourceNotFoundException("Copy not found for code: " + code));
    }

    @PostMapping("/copies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('INVENTORY_MANAGE', 'CATALOG_WRITE')")
    public BookCopy createCopy(@Valid @RequestBody CreateCopyRequest req) {
        return inventoryService.createCopy(new CreateCopyCommand(
                req.editionId(), req.branchId(), req.shelfId(), req.supplierId(),
                req.accessionNumber(), req.barcode(), req.condition(),
                req.acquisitionDate(), req.acquisitionCost(), req.acquisitionSource(), req.notes()
        ));
    }

    @PatchMapping("/copies/{copyId}/state")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public BookCopy changeState(@PathVariable UUID copyId, @Valid @RequestBody TransitionRequest req) {
        return inventoryService.transitionState(copyId, req.status(), req.condition(), req.reason());
    }

    @GetMapping("/copies/{copyId}/history")
    @PreAuthorize("hasAnyAuthority('INVENTORY_MANAGE', 'CATALOG_READ')")
    public List<CopyStateHistory> copyHistory(@PathVariable UUID copyId) {
        return historyRepository.findByCopyIdOrderByChangedAtDesc(copyId);
    }

    // --- Shelves ---
    @GetMapping("/inventory/shelves")
    @PreAuthorize("isAuthenticated()")
    public List<Shelf> listShelves(@RequestParam UUID branchId) {
        return shelfRepository.findByBranchIdOrderByRackCodeAscShelfCodeAsc(branchId);
    }

    @PostMapping("/inventory/shelves")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public Shelf createShelf(@Valid @RequestBody ShelfRequest req) {
        Shelf s = new Shelf();
        s.setBranchId(req.branchId());
        s.setRackCode(req.rackCode().trim().toUpperCase());
        s.setShelfCode(req.shelfCode().trim().toUpperCase());
        s.setFloorLabel(req.floorLabel());
        s.setDescription(req.description());
        return shelfRepository.save(s);
    }

    // --- Transfers ---
    @GetMapping("/inventory/transfers")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public List<BookTransfer> listTransfers() {
        var actor = SecurityUtils.requirePrincipal();
        return transferRepository.findByInstitutionIdOrderByInitiatedAtDesc(actor.getInstitutionId());
    }

    @PostMapping("/inventory/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public BookTransfer initiateTransfer(@Valid @RequestBody TransferRequest req) {
        return inventoryService.initiateTransfer(req.copyId(), req.toBranchId(), req.notes());
    }

    @PostMapping("/inventory/transfers/{transferId}/complete")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public BookTransfer completeTransfer(@PathVariable UUID transferId, @RequestBody(required = false) CompleteTransferRequest req) {
        return inventoryService.completeTransfer(transferId, req != null ? req.destinationShelfId() : null);
    }

    // --- Inventory Stock Audits ---
    @GetMapping("/inventory/audits")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public List<InventoryAudit> listAudits() {
        var actor = SecurityUtils.requirePrincipal();
        return auditRepository.findByInstitutionIdOrderByStartedAtDesc(actor.getInstitutionId());
    }

    @GetMapping("/inventory/audits/{auditId}/items")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public List<InventoryAuditItem> listAuditItems(@PathVariable UUID auditId) {
        return auditItemRepository.findByAuditId(auditId);
    }

    @PostMapping("/inventory/audits")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public InventoryAudit startAudit(@Valid @RequestBody StartAuditRequest req) {
        return inventoryService.startAudit(req.branchId(), req.auditName());
    }

    @PostMapping("/inventory/audits/{auditId}/scan")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public InventoryAuditItem scanCopy(@PathVariable UUID auditId, @Valid @RequestBody ScanAuditRequest req) {
        return inventoryService.scanAuditCopy(auditId, req.code(), req.observedCondition());
    }

    @PostMapping("/inventory/audits/{auditId}/complete")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public InventoryAudit completeAudit(@PathVariable UUID auditId, @RequestBody(required = false) CompleteAuditRequest req) {
        return inventoryService.completeAudit(auditId, req != null && req.markMissingAsLost());
    }

    // --- Suppliers, Purchase Orders & Acquisitions ---
    @GetMapping("/acquisitions/suppliers")
    @PreAuthorize("hasAnyAuthority('ACQUISITION_MANAGE', 'INVENTORY_MANAGE')")
    public List<Supplier> listSuppliers() {
        var actor = SecurityUtils.requirePrincipal();
        return supplierRepository.findByInstitutionIdOrderByNameAsc(actor.getInstitutionId());
    }

    @PostMapping("/acquisitions/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACQUISITION_MANAGE')")
    public Supplier createSupplier(@Valid @RequestBody SupplierRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Supplier s = new Supplier();
        s.setInstitutionId(actor.getInstitutionId());
        s.setName(req.name().trim());
        s.setContactName(req.contactName());
        s.setEmail(req.email());
        s.setPhone(req.phone());
        s.setAddress(req.address());
        s.setGstNumber(req.gstNumber());
        return supplierRepository.save(s);
    }

    @GetMapping("/acquisitions/purchase-orders")
    @PreAuthorize("hasAuthority('ACQUISITION_MANAGE')")
    public List<PurchaseOrder> listPos() {
        var actor = SecurityUtils.requirePrincipal();
        return poRepository.findByInstitutionIdOrderByCreatedAtDesc(actor.getInstitutionId());
    }

    @GetMapping("/acquisitions/purchase-orders/{poId}/items")
    @PreAuthorize("hasAuthority('ACQUISITION_MANAGE')")
    public List<PurchaseOrderItem> listPoItems(@PathVariable UUID poId) {
        return poItemRepository.findByPurchaseOrderId(poId);
    }

    @PostMapping("/acquisitions/purchase-orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACQUISITION_MANAGE')")
    public PurchaseOrder createPo(@Valid @RequestBody CreatePoRequest req) {
        return inventoryService.createPurchaseOrder(req.branchId(), req.supplierId(), req.items());
    }

    @GetMapping("/acquisitions")
    @PreAuthorize("hasAuthority('ACQUISITION_MANAGE')")
    public List<Acquisition> listAcquisitions() {
        var actor = SecurityUtils.requirePrincipal();
        return acquisitionRepository.findByInstitutionIdOrderByAcquiredAtDesc(actor.getInstitutionId());
    }

    @PostMapping("/acquisitions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACQUISITION_MANAGE')")
    public Acquisition createAcquisition(@Valid @RequestBody AcquisitionRequest req) {
        return inventoryService.recordAcquisition(
                req.branchId(), req.purchaseOrderId(), req.acquisitionType(),
                req.donorName(), req.titleId(), req.quantity(), req.totalCost()
        );
    }
}
