package com.libraryos.membership.controller;

import com.libraryos.membership.domain.*;
import com.libraryos.membership.repository.*;
import com.libraryos.membership.service.MembershipService;
import com.libraryos.membership.service.MembershipService.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class MembershipController {

    private final MembershipService membershipService;
    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final AcademicYearRepository academicYearRepository;
    private final ReadingListRepository readingListRepository;
    private final ReadingListItemRepository readingListItemRepository;
    private final MemberRepository memberRepository;
    private final DpdpRequestRepository dpdpRequestRepository;
    private final AuditService auditService;

    public MembershipController(
            MembershipService membershipService,
            DepartmentRepository departmentRepository,
            CourseRepository courseRepository,
            AcademicYearRepository academicYearRepository,
            ReadingListRepository readingListRepository,
            ReadingListItemRepository readingListItemRepository,
            MemberRepository memberRepository,
            DpdpRequestRepository dpdpRequestRepository,
            AuditService auditService
    ) {
        this.membershipService = membershipService;
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.academicYearRepository = academicYearRepository;
        this.readingListRepository = readingListRepository;
        this.readingListItemRepository = readingListItemRepository;
        this.memberRepository = memberRepository;
        this.dpdpRequestRepository = dpdpRequestRepository;
        this.auditService = auditService;
    }

    public record StaffMemberRegisterRequest(
            @NotBlank @Email String email,
            @NotBlank String fullName,
            String phone,
            @NotBlank String password,
            UUID branchId,
            String memberType,
            UUID departmentId,
            UUID courseId,
            int validMonths
    ) {}

    public record ApproveRequest(int validMonths) {}
    public record SuspendRequest(@NotBlank String reason) {}
    public record DepartmentRequest(@NotBlank String code, @NotBlank String name) {}
    public record CourseRequest(@NotBlank String code, @NotBlank String name, int durationYears) {}
    public record AcademicYearRequest(@NotBlank String label, LocalDate startDate, LocalDate endDate, boolean isCurrent) {}
    public record ReadingListRequest(@NotBlank String name, String description, boolean isPublic, boolean isCourseList, UUID courseId) {}
    public record ReadingListItemRequest(UUID titleId, String notes) {}

    @GetMapping("/members")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public Page<MemberSummaryDto> listMembers(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return membershipService.searchMembers(branchId, status, q, PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/members/me")
    @PreAuthorize("isAuthenticated()")
    public MemberSummaryDto me() {
        return membershipService.getMyMemberProfile();
    }

    @GetMapping("/members/me/card")
    @PreAuthorize("isAuthenticated()")
    public DigitalCardDto myCard() {
        return membershipService.getMyDigitalCard();
    }

    @GetMapping("/members/{id}")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public MemberSummaryDto getMember(@PathVariable UUID id) {
        return membershipService.getById(id);
    }

    @GetMapping("/members/lookup/{identifier}")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public MemberSummaryDto lookupMember(@PathVariable String identifier) {
        return membershipService.getByCodeOrQr(identifier);
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('MEMBER_WRITE')")
    public MemberSummaryDto registerByStaff(@Valid @RequestBody StaffMemberRegisterRequest req) {
        return membershipService.registerMemberByStaff(
                req.email(), req.fullName(), req.phone(), req.password(),
                req.branchId(), req.memberType(), req.departmentId(), req.courseId(),
                req.validMonths() > 0 ? req.validMonths() : 12
        );
    }

    @PostMapping("/members/{id}/approve")
    @PreAuthorize("hasAuthority('MEMBER_WRITE')")
    public MemberSummaryDto approve(@PathVariable UUID id, @RequestBody(required = false) ApproveRequest req) {
        int months = (req != null && req.validMonths() > 0) ? req.validMonths() : 12;
        return membershipService.approveAndActivate(id, months);
    }

    @PostMapping("/members/{id}/suspend")
    @PreAuthorize("hasAuthority('MEMBER_WRITE')")
    public MemberSummaryDto suspend(@PathVariable UUID id, @Valid @RequestBody SuspendRequest req) {
        return membershipService.suspendMember(id, req.reason());
    }

    @PostMapping(value = "/members/import-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('MEMBER_WRITE')")
    public BulkMemberImportResult importCsv(@RequestPart("file") MultipartFile file,
                                            @RequestParam(required = false) UUID branchId) {
        return membershipService.bulkImportCsv(file, branchId);
    }

    // --- Departments, Courses, Academic Years ---
    @GetMapping("/departments")
    @PreAuthorize("isAuthenticated()")
    public List<Department> listDepartments() {
        var actor = SecurityUtils.requirePrincipal();
        return departmentRepository.findByInstitutionIdOrderByNameAsc(actor.getInstitutionId());
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public Department createDepartment(@Valid @RequestBody DepartmentRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Department d = new Department();
        d.setInstitutionId(actor.getInstitutionId());
        d.setCode(req.code().trim().toUpperCase());
        d.setName(req.name().trim());
        return departmentRepository.save(d);
    }

    @GetMapping("/departments/{deptId}/courses")
    @PreAuthorize("isAuthenticated()")
    public List<Course> listCourses(@PathVariable UUID deptId) {
        return courseRepository.findByDepartmentIdOrderByNameAsc(deptId);
    }

    @PostMapping("/departments/{deptId}/courses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public Course createCourse(@PathVariable UUID deptId, @Valid @RequestBody CourseRequest req) {
        Course c = new Course();
        c.setDepartmentId(deptId);
        c.setCode(req.code().trim().toUpperCase());
        c.setName(req.name().trim());
        c.setDurationYears(Math.max(1, req.durationYears()));
        return courseRepository.save(c);
    }

    @GetMapping("/academic-years")
    @PreAuthorize("isAuthenticated()")
    public List<AcademicYear> listAcademicYears() {
        var actor = SecurityUtils.requirePrincipal();
        return academicYearRepository.findByInstitutionIdOrderByStartDateDesc(actor.getInstitutionId());
    }

    @PostMapping("/academic-years")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public AcademicYear createAcademicYear(@Valid @RequestBody AcademicYearRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        AcademicYear ay = new AcademicYear();
        ay.setInstitutionId(actor.getInstitutionId());
        ay.setLabel(req.label().trim());
        ay.setStartDate(req.startDate());
        ay.setEndDate(req.endDate());
        ay.setCurrent(req.isCurrent());
        return academicYearRepository.save(ay);
    }

    // --- Reading Lists ---
    @GetMapping("/reading-lists")
    @PreAuthorize("isAuthenticated()")
    public List<ReadingList> myReadingLists() {
        var actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        return readingListRepository.findByMemberIdOrderByCreatedAtDesc(m.getId());
    }

    @GetMapping("/reading-lists/public")
    public List<ReadingList> publicReadingLists() {
        var actor = SecurityUtils.getCurrentPrincipal().orElse(null);
        if (actor != null) {
            return readingListRepository.findByInstitutionIdAndIsPublicTrueOrderByCreatedAtDesc(actor.getInstitutionId());
        }
        return readingListRepository.findAll().stream().filter(ReadingList::isPublic).toList();
    }

    @PostMapping("/reading-lists")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public ReadingList createReadingList(@Valid @RequestBody ReadingListRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        ReadingList rl = new ReadingList();
        rl.setInstitutionId(actor.getInstitutionId());
        rl.setMemberId(m.getId());
        rl.setCourseId(req.courseId());
        rl.setName(req.name().trim());
        rl.setDescription(req.description());
        rl.setPublic(req.isPublic());
        rl.setCourseList(req.isCourseList() && actor.hasRole("FACULTY"));
        return readingListRepository.save(rl);
    }

    @GetMapping("/reading-lists/{listId}/items")
    @PreAuthorize("isAuthenticated()")
    public List<ReadingListItem> getItems(@PathVariable UUID listId) {
        return readingListItemRepository.findByReadingListIdOrderByAddedAtDesc(listId);
    }

    @PostMapping("/reading-lists/{listId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public ReadingListItem addItem(@PathVariable UUID listId, @RequestBody ReadingListItemRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId()).orElseThrow();
        ReadingList rl = readingListRepository.findById(listId).orElseThrow(() -> new ResourceNotFoundException("Reading list not found"));
        if (!rl.getMemberId().equals(m.getId())) {
            throw new ForbiddenOperationException("Cannot edit another member's reading list.");
        }
        ReadingListItem item = new ReadingListItem();
        item.setReadingListId(listId);
        item.setTitleId(req.titleId());
        item.setNotes(req.notes());
        return readingListItemRepository.save(item);
    }

    @DeleteMapping("/reading-lists/{listId}/items/{titleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    @Transactional
    public void removeItem(@PathVariable UUID listId, @PathVariable UUID titleId) {
        var actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId()).orElseThrow();
        ReadingList rl = readingListRepository.findById(listId).orElseThrow(() -> new ResourceNotFoundException("Reading list not found"));
        if (!rl.getMemberId().equals(m.getId())) {
            throw new ForbiddenOperationException("Cannot edit another member's reading list.");
        }
        readingListItemRepository.deleteByReadingListIdAndTitleId(listId, titleId);
    }

    // --- DPDP Personal Data Export & Erasure Request ---
    @GetMapping("/users/me/data-export")
    @PreAuthorize("isAuthenticated()")
    @Transactional
    public Map<String, Object> exportMyPersonalData() {
        var actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId()).orElse(null);
        List<ReadingList> lists = m != null ? readingListRepository.findByMemberIdOrderByCreatedAtDesc(m.getId()) : List.of();

        DpdpRequest req = new DpdpRequest();
        req.setUserId(actor.getUserId());
        req.setRequestType("DATA_EXPORT");
        req.setStatus("COMPLETED");
        req.setCompletedAt(Instant.now());
        dpdpRequestRepository.save(req);

        auditService.log("DPDP_DATA_EXPORT", "USER", actor.getUserId().toString(), Map.of());
        Map<String, Object> export = new LinkedHashMap<>();
        export.put("exportedAt", Instant.now().toString());
        export.put("user", Map.of("id", actor.getUserId(), "email", actor.getEmail(), "fullName", actor.getFullName(), "roles", actor.getRoles()));
        export.put("member", m != null ? membershipService.toSummary(m) : null);
        export.put("readingLists", lists);
        return export;
    }

    @PostMapping("/users/me/erasure-request")
    @PreAuthorize("isAuthenticated()")
    @Transactional
    public DpdpRequest requestErasure(@RequestBody(required = false) Map<String, String> body) {
        var actor = SecurityUtils.requirePrincipal();
        DpdpRequest req = new DpdpRequest();
        req.setUserId(actor.getUserId());
        req.setRequestType("ERASURE_REQUEST");
        req.setStatus("PENDING_ADMIN_REVIEW");
        req.setNotes(body != null ? body.get("notes") : "User requested personal data erasure/anonymization under DPDP Act.");
        DpdpRequest saved = dpdpRequestRepository.save(req);
        auditService.log("DPDP_ERASURE_REQUESTED", "USER", actor.getUserId().toString(), Map.of("requestId", saved.getId().toString()));
        return saved;
    }
}
