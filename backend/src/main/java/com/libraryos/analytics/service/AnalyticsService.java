package com.libraryos.analytics.service;

import com.libraryos.catalog.repository.BookTitleRepository;
import com.libraryos.circulation.repository.LoanRepository;
import com.libraryos.finance.repository.FineRepository;
import com.libraryos.finance.repository.PaymentRepository;
import com.libraryos.iam.repository.BranchRepository;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.reservation.repository.ReservationRepository;
import com.lowagie.text.Document;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class AnalyticsService {

    private final BookTitleRepository titleRepository;
    private final BookCopyRepository copyRepository;
    private final LoanRepository loanRepository;
    private final FineRepository fineRepository;
    private final PaymentRepository paymentRepository;
    private final MemberRepository memberRepository;
    private final BranchRepository branchRepository;
    private final ReservationRepository reservationRepository;

    @PersistenceContext
    private EntityManager em;

    public AnalyticsService(
            BookTitleRepository titleRepository,
            BookCopyRepository copyRepository,
            LoanRepository loanRepository,
            FineRepository fineRepository,
            PaymentRepository paymentRepository,
            MemberRepository memberRepository,
            BranchRepository branchRepository,
            ReservationRepository reservationRepository
    ) {
        this.titleRepository = titleRepository;
        this.copyRepository = copyRepository;
        this.loanRepository = loanRepository;
        this.fineRepository = fineRepository;
        this.paymentRepository = paymentRepository;
        this.memberRepository = memberRepository;
        this.branchRepository = branchRepository;
        this.reservationRepository = reservationRepository;
    }

    public record OverviewKpis(
            long totalTitles,
            long totalCopies,
            long availableCopies,
            long issuedCopies,
            long reservedCopies,
            long lostAndDamagedCopies,
            long activeLoans,
            long overdueLoans,
            long activeMembers,
            long suspendedMembers,
            BigDecimal outstandingFines,
            BigDecimal totalFinesCollected,
            long branchCount
    ) {}

    public record NamedMetric(String label, long count) {}
    public record BranchMetric(String branchCode, String branchName, long totalCopies, long issuedCopies, long activeLoans) {}

    @Transactional(readOnly = true)
    public OverviewKpis getOverview(UUID institutionId) {
        long titles = titleRepository.countByInstitutionIdAndArchivedAtIsNull(institutionId);
        long copies = copyRepository.countByInstitutionId(institutionId);
        long available = copyRepository.countByInstitutionIdAndStatus(institutionId, "AVAILABLE");
        long issued = copyRepository.countByInstitutionIdAndStatus(institutionId, "ISSUED");
        long reserved = copyRepository.countByInstitutionIdAndStatus(institutionId, "RESERVED");
        long lost = copyRepository.countByInstitutionIdAndStatus(institutionId, "LOST");
        long damaged = copyRepository.countByInstitutionIdAndStatus(institutionId, "DAMAGED");
        long activeLoans = loanRepository.countByInstitutionIdAndStatusIn(institutionId, List.of("ACTIVE", "OVERDUE"));
        long overdueLoans = loanRepository.countByInstitutionIdAndStatusIn(institutionId, List.of("OVERDUE"));

        long activeMembers = countMembersByStatus(institutionId, "ACTIVE");
        long suspendedMembers = countMembersByStatus(institutionId, "SUSPENDED");
        BigDecimal outstanding = fineRepository.sumTotalOutstandingByInstitution(institutionId);
        BigDecimal collected = paymentRepository.sumCollectedByInstitution(institutionId);
        long branches = branchRepository.findByInstitutionIdOrderByIsMainDescNameAsc(institutionId).size();

        return new OverviewKpis(
                titles, copies, available, issued, reserved, lost + damaged,
                activeLoans, overdueLoans, activeMembers, suspendedMembers,
                outstanding, collected, branches
        );
    }

    @SuppressWarnings("unchecked")
    @Transactional(readOnly = true)
    public List<NamedMetric> getMostBorrowedBooks(UUID institutionId) {
        List<Object[]> rows = em.createNativeQuery("""
                SELECT bt.title, COUNT(l.id) AS borrow_count
                FROM loans l
                JOIN book_copies bc ON bc.id = l.copy_id
                JOIN book_editions be ON be.id = bc.edition_id
                JOIN book_titles bt ON bt.id = be.title_id
                WHERE l.institution_id = :instId
                GROUP BY bt.id, bt.title
                ORDER BY borrow_count DESC
                LIMIT 10
                """)
                .setParameter("instId", institutionId)
                .getResultList();
        return rows.stream().map(r -> new NamedMetric(String.valueOf(r[0]), ((Number) r[1]).longValue())).toList();
    }

    @SuppressWarnings("unchecked")
    @Transactional(readOnly = true)
    public List<NamedMetric> getPopularCategories(UUID institutionId) {
        List<Object[]> rows = em.createNativeQuery("""
                SELECT COALESCE(c.name, 'Uncategorized'), COUNT(l.id) AS borrow_count
                FROM loans l
                JOIN book_copies bc ON bc.id = l.copy_id
                JOIN book_editions be ON be.id = bc.edition_id
                JOIN book_titles bt ON bt.id = be.title_id
                LEFT JOIN categories c ON c.id = bt.category_id
                WHERE l.institution_id = :instId
                GROUP BY c.name
                ORDER BY borrow_count DESC
                LIMIT 8
                """)
                .setParameter("instId", institutionId)
                .getResultList();
        return rows.stream().map(r -> new NamedMetric(String.valueOf(r[0]), ((Number) r[1]).longValue())).toList();
    }

    @SuppressWarnings("unchecked")
    @Transactional(readOnly = true)
    public List<BranchMetric> getBranchPerformance(UUID institutionId) {
        List<Object[]> rows = em.createNativeQuery("""
                SELECT b.code, b.name,
                       COUNT(bc.id) AS total_copies,
                       COUNT(bc.id) FILTER (WHERE bc.status = 'ISSUED') AS issued_copies,
                       (SELECT COUNT(*) FROM loans l WHERE l.branch_id = b.id AND l.status IN ('ACTIVE', 'OVERDUE')) AS active_loans
                FROM branches b
                LEFT JOIN book_copies bc ON bc.branch_id = b.id
                WHERE b.institution_id = :instId
                GROUP BY b.id, b.code, b.name
                ORDER BY b.name ASC
                """)
                .setParameter("instId", institutionId)
                .getResultList();
        return rows.stream().map(r -> new BranchMetric(
                String.valueOf(r[0]), String.valueOf(r[1]),
                ((Number) r[2]).longValue(), ((Number) r[3]).longValue(), ((Number) r[4]).longValue()
        )).toList();
    }

    public byte[] exportExecutiveReportCsv(UUID institutionId) {
        OverviewKpis kpis = getOverview(institutionId);
        StringBuilder sb = new StringBuilder();
        sb.append("metric,value\n");
        sb.append("total_titles,").append(kpis.totalTitles()).append("\n");
        sb.append("total_copies,").append(kpis.totalCopies()).append("\n");
        sb.append("available_copies,").append(kpis.availableCopies()).append("\n");
        sb.append("issued_copies,").append(kpis.issuedCopies()).append("\n");
        sb.append("overdue_loans,").append(kpis.overdueLoans()).append("\n");
        sb.append("active_members,").append(kpis.activeMembers()).append("\n");
        sb.append("outstanding_fines_inr,").append(kpis.outstandingFines()).append("\n");
        sb.append("collected_fines_inr,").append(kpis.totalFinesCollected()).append("\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportExecutiveReportPdf(UUID institutionId) {
        OverviewKpis kpis = getOverview(institutionId);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document();
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph("LibraryOS — Executive Analytics Report", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16)));
            doc.add(new Paragraph("Total Bibliographic Titles: " + kpis.totalTitles()));
            doc.add(new Paragraph("Total Physical Copies: " + kpis.totalCopies()));
            doc.add(new Paragraph("Available Copies: " + kpis.availableCopies()));
            doc.add(new Paragraph("Issued Copies: " + kpis.issuedCopies()));
            doc.add(new Paragraph("Overdue Loans: " + kpis.overdueLoans()));
            doc.add(new Paragraph("Active Members: " + kpis.activeMembers()));
            doc.add(new Paragraph("Outstanding Fines (INR): " + kpis.outstandingFines()));
            doc.add(new Paragraph("Total Fines Collected (INR): " + kpis.totalFinesCollected()));
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to export executive PDF report", e);
        }
    }

    private long countMembersByStatus(UUID institutionId, String status) {
        Number n = (Number) em.createNativeQuery("SELECT COUNT(*) FROM members WHERE institution_id = :instId AND status = :status")
                .setParameter("instId", institutionId)
                .setParameter("status", status)
                .getSingleResult();
        return n.longValue();
    }
}
