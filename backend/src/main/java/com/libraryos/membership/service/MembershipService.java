package com.libraryos.membership.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.libraryos.iam.domain.Role;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.domain.UserRole;
import com.libraryos.iam.repository.RoleRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.iam.repository.UserRoleRepository;
import com.libraryos.membership.domain.*;
import com.libraryos.membership.repository.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.opencsv.CSVReaderHeaderAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class MembershipService {

    private final MemberRepository memberRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final OutboxPort outboxPort;

    public MembershipService(
            MemberRepository memberRepository,
            MembershipRepository membershipRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            OutboxPort outboxPort
    ) {
        this.memberRepository = memberRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.outboxPort = outboxPort;
    }

    public record MemberSummaryDto(
            UUID id,
            UUID userId,
            UUID branchId,
            UUID departmentId,
            UUID courseId,
            String memberCode,
            String memberType,
            String fullName,
            String email,
            String qrToken,
            String status,
            String suspensionReason,
            LocalDate membershipEndDate
    ) {}

    public record DigitalCardDto(
            UUID memberId,
            String memberCode,
            String fullName,
            String email,
            String memberType,
            String status,
            LocalDate validUntil,
            String qrToken,
            String qrPngBase64
    ) {}

    public record BulkMemberImportResult(int imported, int skipped, List<String> errors) {}

    @Transactional(readOnly = true)
    public Page<MemberSummaryDto> searchMembers(UUID branchId, String status, String q, Pageable pageable) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        UUID effectiveBranch = (actor.hasRole("SUPER_ADMIN") || actor.hasRole("LIBRARY_ADMIN"))
                ? branchId : actor.getBranchId();
        return memberRepository.searchMembers(actor.getInstitutionId(), effectiveBranch, status, q, pageable)
                .map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public MemberSummaryDto getById(UUID memberId) {
        Member m = memberRepository.findById(memberId).orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(m.getInstitutionId());
        return toSummary(m);
    }

    @Transactional(readOnly = true)
    public MemberSummaryDto getByCodeOrQr(String identifier) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByInstitutionIdAndMemberCode(actor.getInstitutionId(), identifier.trim())
                .or(() -> memberRepository.findByQrToken(identifier.trim()))
                .orElseThrow(() -> new ResourceNotFoundException("Member not found for code/QR: " + identifier));
        SecurityUtils.assertInstitutionAccess(m.getInstitutionId());
        return toSummary(m);
    }

    @Transactional(readOnly = true)
    public MemberSummaryDto getMyMemberProfile() {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        return toSummary(m);
    }

    @Transactional
    public MemberSummaryDto registerMemberByStaff(
            String email, String fullName, String phone, String password,
            UUID branchId, String memberType, UUID departmentId, UUID courseId, int validMonths
    ) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        String normEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normEmail)) {
            throw new ConflictException("EMAIL_EXISTS", "Email already registered.");
        }
        String type = memberType != null ? memberType.trim().toUpperCase() : "STUDENT";
        String roleCode = "FACULTY".equals(type) ? "FACULTY" : "STUDENT";
        Role role = roleRepository.findByCode(roleCode).orElseThrow(() -> new ResourceNotFoundException("Role missing"));

        User u = new User();
        u.setInstitutionId(actor.getInstitutionId());
        u.setPrimaryBranchId(branchId != null ? branchId : actor.getBranchId());
        u.setEmail(normEmail);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setFullName(fullName.trim());
        u.setPhone(phone);
        u.setStatus("ACTIVE");
        u.setEmailVerified(true);
        User savedUser = userRepository.save(u);

        UserRole ur = new UserRole();
        ur.setUserId(savedUser.getId());
        ur.setRole(role);
        ur.setBranchId(u.getPrimaryBranchId());
        ur.setAssignedBy(actor.getUserId());
        userRoleRepository.save(ur);

        Member m = new Member();
        m.setUserId(savedUser.getId());
        m.setInstitutionId(actor.getInstitutionId());
        m.setBranchId(u.getPrimaryBranchId());
        m.setDepartmentId(departmentId);
        m.setCourseId(courseId);
        m.setMemberType(type);
        m.setMemberCode(("FACULTY".equals(type) ? "FAC-" : "STU-") + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        m.setQrToken("LIBQR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        m.setStatus("ACTIVE");
        Member savedMember = memberRepository.save(m);

        Membership ms = new Membership();
        ms.setMemberId(savedMember.getId());
        ms.setPlanName(type + "_STANDARD");
        ms.setStartDate(LocalDate.now());
        ms.setEndDate(LocalDate.now().plusMonths(Math.max(1, validMonths)));
        ms.setStatus("ACTIVE");
        ms.setApprovedBy(actor.getUserId());
        membershipRepository.save(ms);

        auditService.log("MEMBER_REGISTERED", "MEMBER", savedMember.getId().toString(), Map.of("memberCode", savedMember.getMemberCode()));
        return toSummary(savedMember);
    }

    @Transactional
    public MemberSummaryDto approveAndActivate(UUID memberId, int validMonths) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findById(memberId).orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(m.getInstitutionId());
        m.setStatus("ACTIVE");
        m.setSuspensionReason(null);
        m.setUpdatedAt(Instant.now());
        memberRepository.save(m);

        User user = userRepository.findById(m.getUserId()).orElseThrow();
        user.setStatus("ACTIVE");
        user.setEmailVerified(true);
        userRepository.save(user);

        Membership ms = new Membership();
        ms.setMemberId(m.getId());
        ms.setPlanName(m.getMemberType() + "_RENEWAL");
        ms.setStartDate(LocalDate.now());
        ms.setEndDate(LocalDate.now().plusMonths(Math.max(1, validMonths)));
        ms.setStatus("ACTIVE");
        ms.setApprovedBy(actor.getUserId());
        membershipRepository.save(ms);

        auditService.log("MEMBER_APPROVED", "MEMBER", m.getId().toString(), Map.of("validMonths", validMonths));
        return toSummary(m);
    }

    @Transactional
    public MemberSummaryDto suspendMember(UUID memberId, String reason) {
        Member m = memberRepository.findById(memberId).orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(m.getInstitutionId());
        m.setStatus("SUSPENDED");
        m.setSuspensionReason(reason);
        m.setUpdatedAt(Instant.now());
        memberRepository.save(m);
        auditService.log("MEMBER_SUSPENDED", "MEMBER", m.getId().toString(), Map.of("reason", String.valueOf(reason)));
        return toSummary(m);
    }

    @Transactional(readOnly = true)
    public DigitalCardDto getMyDigitalCard() {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        User u = userRepository.findById(m.getUserId()).orElseThrow();
        LocalDate validUntil = membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(m.getId(), "ACTIVE")
                .map(Membership::getEndDate)
                .orElse(null);

        String qrPngBase64 = renderQrBase64(m.getQrToken());
        return new DigitalCardDto(m.getId(), m.getMemberCode(), u.getFullName(), u.getEmail(),
                m.getMemberType(), m.getStatus(), validUntil, m.getQrToken(), qrPngBase64);
    }

    @Transactional
    public BulkMemberImportResult bulkImportCsv(MultipartFile file, UUID branchId) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        UUID targetBranch = branchId != null ? branchId : actor.getBranchId();
        int imported = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        try (CSVReaderHeaderAware reader = new CSVReaderHeaderAware(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            Map<String, String> row;
            int rowNum = 1;
            while ((row = reader.readMap()) != null) {
                rowNum++;
                try {
                    String email = row.getOrDefault("email", "").trim().toLowerCase();
                    String fullName = row.getOrDefault("full_name", "").trim();
                    String memberType = row.getOrDefault("member_type", "STUDENT").trim().toUpperCase();
                    if (email.isBlank() || fullName.isBlank()) {
                        skipped++;
                        errors.add("Row " + rowNum + ": missing email or full_name");
                        continue;
                    }
                    if (userRepository.existsByEmailIgnoreCase(email)) {
                        skipped++;
                        errors.add("Row " + rowNum + ": duplicate email " + email);
                        continue;
                    }
                    String tempPass = "LibTemp@" + UUID.randomUUID().toString().substring(0, 8);
                    registerMemberByStaff(email, fullName, row.get("phone"), tempPass, targetBranch, memberType, null, null, 12);
                    imported++;
                } catch (Exception e) {
                    skipped++;
                    errors.add("Row " + rowNum + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "CSV_PARSE_ERROR", "Unable to read CSV file: " + e.getMessage());
        }
        return new BulkMemberImportResult(imported, skipped, errors);
    }

    public MemberSummaryDto toSummary(Member m) {
        User u = userRepository.findById(m.getUserId()).orElse(null);
        LocalDate endDate = membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(m.getId(), "ACTIVE")
                .map(Membership::getEndDate)
                .orElse(null);
        return new MemberSummaryDto(
                m.getId(),
                m.getUserId(),
                m.getBranchId(),
                m.getDepartmentId(),
                m.getCourseId(),
                m.getMemberCode(),
                m.getMemberType(),
                u != null ? u.getFullName() : "Unknown",
                u != null ? u.getEmail() : "",
                m.getQrToken(),
                m.getStatus(),
                m.getSuspensionReason(),
                endDate
        );
    }

    private String renderQrBase64(String content) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 220, 220);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate QR code", e);
        }
    }
}
