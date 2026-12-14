package com.libraryos.seating.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.libraryos.iam.domain.Institution;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class MembershipCardService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final MembershipCardRepository cardRepository;
    private final CardRevocationRepository revocationRepository;
    private final SeatMembershipRepository seatMembershipRepository;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final SeatRepository seatRepository;
    private final ShiftDefinitionRepository shiftRepository;
    private final MembershipPlanRepository planRepository;
    private final InstitutionRepository institutionRepository;
    private final AuditService auditService;

    public MembershipCardService(
            MembershipCardRepository cardRepository,
            CardRevocationRepository revocationRepository,
            SeatMembershipRepository seatMembershipRepository,
            MemberRepository memberRepository,
            UserRepository userRepository,
            SeatRepository seatRepository,
            ShiftDefinitionRepository shiftRepository,
            MembershipPlanRepository planRepository,
            InstitutionRepository institutionRepository,
            AuditService auditService
    ) {
        this.cardRepository = cardRepository;
        this.revocationRepository = revocationRepository;
        this.seatMembershipRepository = seatMembershipRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.seatRepository = seatRepository;
        this.shiftRepository = shiftRepository;
        this.planRepository = planRepository;
        this.institutionRepository = institutionRepository;
        this.auditService = auditService;
    }

    @Transactional
    public MembershipCard issueCard(UUID seatMembershipId, UUID performedBy) {
        SeatMembership sm = seatMembershipRepository.findById(seatMembershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat membership not found"));

        // Revoke previous active cards for this membership on reissuance
        for (MembershipCard prev : cardRepository.findBySeatMembershipIdAndStatus(seatMembershipId, "ACTIVE")) {
            revokeCardInternal(prev, "Replaced by reissued card", performedBy);
        }

        MembershipCard card = new MembershipCard();
        card.setInstitutionId(sm.getInstitutionId());
        card.setMemberId(sm.getMemberId());
        card.setSeatMembershipId(sm.getId());
        card.setCardNumber("CARD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        card.setQrToken(generateOpaqueToken());
        card.setStatus("ACTIVE");
        card.setExpiresAt(sm.getEndAt());
        card.setIssuedBy(performedBy);
        MembershipCard saved = cardRepository.save(card);

        auditService.log("MEMBERSHIP_CARD_ISSUED", "MembershipCard", saved.getId().toString(),
                Map.of("cardNumber", saved.getCardNumber(), "memberId", sm.getMemberId().toString()));
        return saved;
    }

    @Transactional
    public MembershipCard revokeCard(UUID cardId, String reason) {
        MembershipCard card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership card not found"));
        SecurityUtils.assertInstitutionAccess(card.getInstitutionId());
        UserPrincipal p = SecurityUtils.requirePrincipal();
        return revokeCardInternal(card, reason, p.getUserId());
    }

    private MembershipCard revokeCardInternal(MembershipCard card, String reason, UUID performedBy) {
        if ("REVOKED".equals(card.getStatus())) {
            return card;
        }
        card.setStatus("REVOKED");
        card.setRevokedAt(Instant.now());
        card.setRevocationReason(reason);
        MembershipCard saved = cardRepository.save(card);

        CardRevocation rev = new CardRevocation();
        rev.setCardId(saved.getId());
        rev.setRevokedBy(performedBy);
        rev.setReason(reason != null && !reason.isBlank() ? reason : "Revoked");
        revocationRepository.save(rev);

        auditService.log("MEMBERSHIP_CARD_REVOKED", "MembershipCard", saved.getId().toString(),
                Map.of("cardNumber", saved.getCardNumber(), "reason", rev.getReason()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> verifyQrToken(String qrToken) {
        MembershipCard card = cardRepository.findByQrToken(qrToken)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVALID_QR", "Unrecognized membership QR code"));
        SecurityUtils.assertInstitutionAccess(card.getInstitutionId());

        if ("REVOKED".equals(card.getStatus())) {
            throw new BusinessException(HttpStatus.GONE, "CARD_REVOKED", "Membership card has been revoked");
        }
        if ("EXPIRED".equals(card.getStatus()) || (card.getExpiresAt() != null && card.getExpiresAt().isBefore(Instant.now()))) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "CARD_EXPIRED", "Membership card has expired");
        }

        Member member = memberRepository.findById(card.getMemberId())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        User user = userRepository.findById(member.getUserId()).orElse(null);
        SeatMembership sm = card.getSeatMembershipId() != null
                ? seatMembershipRepository.findById(card.getSeatMembershipId()).orElse(null)
                : null;
        if (sm != null && !"ACTIVE".equals(sm.getStatus()) && !"EXPIRING_SOON".equals(sm.getStatus())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "MEMBERSHIP_NOT_ACTIVE",
                    "Linked seat membership status is " + sm.getStatus());
        }

        Seat seat = sm != null && sm.getSeatId() != null ? seatRepository.findById(sm.getSeatId()).orElse(null) : null;
        ShiftDefinition shift = sm != null && sm.getShiftId() != null ? shiftRepository.findById(sm.getShiftId()).orElse(null) : null;
        MembershipPlan plan = sm != null ? planRepository.findById(sm.getPlanId()).orElse(null) : null;

        Map<String, Object> res = new HashMap<>();
        res.put("valid", true);
        res.put("cardId", card.getId());
        res.put("cardNumber", card.getCardNumber());
        res.put("memberId", member.getId());
        res.put("memberCode", member.getMemberCode());
        res.put("memberName", user != null ? user.getFullName() : member.getMemberCode());
        res.put("seatNumber", seat != null ? seat.getSeatNumber() : "FLEXIBLE");
        res.put("seatId", seat != null ? seat.getId() : null);
        res.put("shiftName", shift != null ? shift.getName() : "All-Day");
        res.put("planName", plan != null ? plan.getName() : "Standard");
        res.put("membershipStatus", sm != null ? sm.getStatus() : member.getStatus());
        res.put("expiresAt", card.getExpiresAt());
        return res;
    }

    public byte[] renderQrPng(String qrToken, int sizePx) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(qrToken, BarcodeFormat.QR_CODE, sizePx, sizePx);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "QR_RENDER_FAILED", "Failed to generate QR image");
        }
    }

    @Transactional(readOnly = true)
    public byte[] renderCr80CardPdf(UUID cardId) {
        MembershipCard card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found"));
        SecurityUtils.assertInstitutionAccess(card.getInstitutionId());
        return renderCardsPdfInternal(List.of(card), false);
    }

    @Transactional(readOnly = true)
    public byte[] renderBulkCardsA4Pdf(List<UUID> cardIds) {
        List<MembershipCard> cards = cardRepository.findAllById(cardIds);
        for (MembershipCard c : cards) {
            SecurityUtils.assertInstitutionAccess(c.getInstitutionId());
        }
        return renderCardsPdfInternal(cards, true);
    }

    private byte[] renderCardsPdfInternal(List<MembershipCard> cards, boolean a4Sheet) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // CR80 dimensions = 85.6mm x 53.98mm = ~242.6pt x 153pt
            Rectangle pageSize = a4Sheet ? PageSize.A4 : new Rectangle(243, 153);
            Document doc = new Document(pageSize, a4Sheet ? 24 : 10, a4Sheet ? 24 : 10, a4Sheet ? 24 : 10, a4Sheet ? 24 : 10);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 8);
            PdfPTable sheetTable = a4Sheet ? new PdfPTable(2) : null;
            if (sheetTable != null) sheetTable.setWidthPercentage(100);

            for (MembershipCard card : cards) {
                Member member = memberRepository.findById(card.getMemberId()).orElse(null);
                User user = member != null ? userRepository.findById(member.getUserId()).orElse(null) : null;
                SeatMembership sm = card.getSeatMembershipId() != null ? seatMembershipRepository.findById(card.getSeatMembershipId()).orElse(null) : null;
                Seat seat = sm != null && sm.getSeatId() != null ? seatRepository.findById(sm.getSeatId()).orElse(null) : null;
                ShiftDefinition shift = sm != null && sm.getShiftId() != null ? shiftRepository.findById(sm.getShiftId()).orElse(null) : null;
                Institution inst = institutionRepository.findById(card.getInstitutionId()).orElse(null);

                PdfPTable cardBox = new PdfPTable(new float[]{2.2f, 1.1f});
                cardBox.setWidthPercentage(100);
                Paragraph info = new Paragraph();
                info.add(new Paragraph((inst != null ? inst.getName() : "LibraryOS") + " — Study Pass\n", titleFont));
                info.add(new Paragraph("Member: " + (user != null ? user.getFullName() : "-") + "\n", bodyFont));
                info.add(new Paragraph("Member ID: " + (member != null ? member.getMemberCode() : "-") + "\n", bodyFont));
                info.add(new Paragraph("Card No: " + card.getCardNumber() + "\n", bodyFont));
                info.add(new Paragraph("Seat: " + (seat != null ? seat.getSeatNumber() : "FLEX") + " | Shift: " + (shift != null ? shift.getName() : "All-Day") + "\n", bodyFont));
                info.add(new Paragraph("Valid Until: " + (card.getExpiresAt() != null ? card.getExpiresAt().toString().substring(0, 10) : "-"), bodyFont));

                cardBox.addCell(info);
                Image qrImg = Image.getInstance(renderQrPng(card.getQrToken(), 120));
                qrImg.scaleToFit(72, 72);
                cardBox.addCell(qrImg);

                if (a4Sheet && sheetTable != null) {
                    sheetTable.addCell(cardBox);
                } else {
                    doc.add(cardBox);
                    doc.newPage();
                }
            }
            if (a4Sheet && sheetTable != null) {
                if (cards.size() % 2 == 1) sheetTable.addCell("");
                doc.add(sheetTable);
            }
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF_RENDER_FAILED", "Failed to render membership card PDF");
        }
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return "SEATQR-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
