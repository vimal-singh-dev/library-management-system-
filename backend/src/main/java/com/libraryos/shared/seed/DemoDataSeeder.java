package com.libraryos.shared.seed;

import com.libraryos.catalog.domain.*;
import com.libraryos.catalog.repository.*;
import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.domain.Holiday;
import com.libraryos.circulation.domain.Loan;
import com.libraryos.circulation.repository.BorrowingPolicyRepository;
import com.libraryos.circulation.repository.HolidayRepository;
import com.libraryos.circulation.repository.LoanRepository;
import com.libraryos.finance.domain.Fine;
import com.libraryos.finance.repository.FineRepository;
import com.libraryos.iam.domain.*;
import com.libraryos.iam.repository.*;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.domain.Shelf;
import com.libraryos.inventory.domain.Supplier;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.inventory.repository.ShelfRepository;
import com.libraryos.inventory.repository.SupplierRepository;
import com.libraryos.membership.domain.*;
import com.libraryos.membership.repository.*;
import com.libraryos.notification.domain.Notification;
import com.libraryos.notification.repository.NotificationRepository;
import com.libraryos.reservation.domain.Reservation;
import com.libraryos.reservation.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Component
@Order(1)
@ConditionalOnProperty(name = "libraryos.features.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final InstitutionRepository institutionRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final AcademicYearRepository academicYearRepository;
    private final MemberRepository memberRepository;
    private final MembershipRepository membershipRepository;
    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;
    private final PublisherRepository publisherRepository;
    private final BookTitleRepository titleRepository;
    private final BookEditionRepository editionRepository;
    private final ShelfRepository shelfRepository;
    private final SupplierRepository supplierRepository;
    private final BookCopyRepository copyRepository;
    private final BorrowingPolicyRepository policyRepository;
    private final HolidayRepository holidayRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final NotificationRepository notificationRepository;

    public DemoDataSeeder(
            InstitutionRepository institutionRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            DepartmentRepository departmentRepository,
            CourseRepository courseRepository,
            AcademicYearRepository academicYearRepository,
            MemberRepository memberRepository,
            MembershipRepository membershipRepository,
            CategoryRepository categoryRepository,
            AuthorRepository authorRepository,
            PublisherRepository publisherRepository,
            BookTitleRepository titleRepository,
            BookEditionRepository editionRepository,
            ShelfRepository shelfRepository,
            SupplierRepository supplierRepository,
            BookCopyRepository copyRepository,
            BorrowingPolicyRepository policyRepository,
            HolidayRepository holidayRepository,
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            FineRepository fineRepository,
            NotificationRepository notificationRepository
    ) {
        this.institutionRepository = institutionRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.academicYearRepository = academicYearRepository;
        this.memberRepository = memberRepository;
        this.membershipRepository = membershipRepository;
        this.categoryRepository = categoryRepository;
        this.authorRepository = authorRepository;
        this.publisherRepository = publisherRepository;
        this.titleRepository = titleRepository;
        this.editionRepository = editionRepository;
        this.shelfRepository = shelfRepository;
        this.supplierRepository = supplierRepository;
        this.copyRepository = copyRepository;
        this.policyRepository = policyRepository;
        this.holidayRepository = holidayRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
        this.notificationRepository = notificationRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (institutionRepository.findByCode("NIES").isPresent()) {
            return;
        }
        log.info("Seeding LibraryOS development demo data...");

        Institution inst = new Institution();
        inst.setCode("NIES");
        inst.setName("National Institute of Engineering & Sciences");
        inst.setInstitutionType("UNIVERSITY");
        inst.setTimezone("Asia/Kolkata");
        inst.setCurrency("INR");
        inst = institutionRepository.save(inst);

        Branch mainBranch = createBranch(inst.getId(), "MAIN", "Main Central Library", "Central Academic Block, Campus North", true);
        Branch engBranch = createBranch(inst.getId(), "ENG", "Engineering & CS Branch", "Turing Innovation Wing, Floor 2", false);
        Branch medBranch = createBranch(inst.getId(), "MED", "Health & Sciences Branch", "Pasteur Research Block", false);

        Department cse = createDept(inst.getId(), "CSE", "Computer Science & Engineering");
        Department ece = createDept(inst.getId(), "ECE", "Electronics & Communication");
        Course btechCs = createCourse(cse.getId(), "BTECH-CS", "B.Tech Computer Science", 4);
        AcademicYear ay = new AcademicYear();
        ay.setInstitutionId(inst.getId());
        ay.setLabel("2026-2027");
        ay.setStartDate(LocalDate.of(2026, 7, 1));
        ay.setEndDate(LocalDate.of(2027, 6, 30));
        ay.setCurrent(true);
        ay = academicYearRepository.save(ay);

        // Dev-only demo accounts
        User superAdmin = createUser(inst.getId(), mainBranch.getId(), "superadmin@libraryos.local", "Dr. Meera Nair", "SUPER_ADMIN");
        User libAdmin = createUser(inst.getId(), mainBranch.getId(), "admin@libraryos.local", "Rajesh Kulkarni", "LIBRARY_ADMIN");
        User librarian = createUser(inst.getId(), mainBranch.getId(), "librarian@libraryos.local", "Ananya Sharma", "LIBRARIAN");
        User facultyUser = createUser(inst.getId(), mainBranch.getId(), "faculty@libraryos.local", "Prof. Vikram Rao", "FACULTY");
        User studentUser = createUser(inst.getId(), mainBranch.getId(), "student@libraryos.local", "Aarav Patel", "STUDENT");
        User student2User = createUser(inst.getId(), engBranch.getId(), "student2@libraryos.local", "Diya Menon", "STUDENT");

        Member facultyMember = createMember(facultyUser, inst.getId(), mainBranch.getId(), cse.getId(), null, ay.getId(), "FAC-2026-001", "FACULTY");
        Member studentMember = createMember(studentUser, inst.getId(), mainBranch.getId(), cse.getId(), btechCs.getId(), ay.getId(), "STU-2026-101", "STUDENT");
        Member student2Member = createMember(student2User, inst.getId(), engBranch.getId(), ece.getId(), null, ay.getId(), "STU-2026-102", "STUDENT");

        createPolicy(inst.getId(), "STUDENT", "BOOK", 5, 14, 2, 7, 1, "5.00", "500.00", "200.00");
        createPolicy(inst.getId(), "FACULTY", "BOOK", 15, 60, 4, 15, 3, "2.00", "300.00", "500.00");
        createPolicy(inst.getId(), "STAFF", "BOOK", 8, 30, 2, 14, 2, "5.00", "400.00", "300.00");

        createHoliday(inst.getId(), LocalDate.of(2026, 1, 26), "Republic Day", true);
        createHoliday(inst.getId(), LocalDate.of(2026, 8, 15), "Independence Day", true);
        createHoliday(inst.getId(), LocalDate.of(2026, 10, 2), "Gandhi Jayanti", true);

        Shelf s1 = createShelf(mainBranch.getId(), "R-01", "S-A", "Floor 1 - CS & Systems");
        Shelf s2 = createShelf(engBranch.getId(), "R-04", "S-B", "Floor 2 - Algorithms");
        Supplier sup = new Supplier();
        sup.setInstitutionId(inst.getId());
        sup.setName("Academic Press Distributors India");
        sup.setEmail("orders@academicpress.example");
        sup = supplierRepository.save(sup);

        Category csCat = createCategory(inst.getId(), "CS", "Computer Science");
        Category seCat = createCategory(inst.getId(), "SE", "Software Engineering");
        Category mathCat = createCategory(inst.getId(), "MATH", "Mathematics & Algorithms");

        Publisher oreilly = createPublisher(inst.getId(), "O'Reilly Media");
        Publisher pearson = createPublisher(inst.getId(), "Pearson Education");
        Publisher mitPress = createPublisher(inst.getId(), "MIT Press");

        BookCopy copy1 = seedBook(inst.getId(), mainBranch.getId(), s1.getId(), sup.getId(), csCat.getId(), oreilly.getId(),
                "Designing Data-Intensive Applications", "The Big Ideas Behind Reliable, Scalable, and Maintainable Systems",
                "Martin Kleppmann", "9781449373320", "005.74", "Distributed Systems", 2017, 750, "ACC-2026-0001", "ACC-2026-0002");

        BookCopy copy3 = seedBook(inst.getId(), mainBranch.getId(), s1.getId(), sup.getId(), seCat.getId(), pearson.getId(),
                "Clean Code", "A Handbook of Agile Software Craftsmanship",
                "Robert C. Martin", "9780132350884", "005.1", "Software Craftsmanship", 2008, 464, "ACC-2026-0003", "ACC-2026-0004");

        seedBook(inst.getId(), engBranch.getId(), s2.getId(), sup.getId(), mathCat.getId(), mitPress.getId(),
                "Introduction to Algorithms", "Fourth Edition",
                "Thomas H. Cormen", "9780262046305", "005.1", "Algorithms", 2022, 1312, "ACC-2026-0005", "ACC-2026-0006");

        seedBook(inst.getId(), mainBranch.getId(), s1.getId(), sup.getId(), seCat.getId(), pearson.getId(),
                "Effective Java", "Third Edition",
                "Joshua Bloch", "9780134685991", "005.133", "Java Programming", 2018, 412, "ACC-2026-0007", "ACC-2026-0008");

        seedBook(inst.getId(), medBranch.getId(), null, sup.getId(), csCat.getId(), mitPress.getId(),
                "Deep Learning", "Adaptive Computation and Machine Learning",
                "Ian Goodfellow", "9780262035613", "006.31", "Artificial Intelligence", 2016, 800, "ACC-2026-0009", "ACC-2026-0010");

        // Active loan + Overdue loan + Unpaid fine + Reservation + Welcome Notification
        Loan activeLoan = new Loan();
        activeLoan.setInstitutionId(inst.getId());
        activeLoan.setBranchId(mainBranch.getId());
        activeLoan.setCopyId(copy1.getId());
        activeLoan.setMemberId(studentMember.getId());
        activeLoan.setIssuedBy(librarian.getId());
        activeLoan.setIssuedAt(Instant.now().minus(3, ChronoUnit.DAYS));
        activeLoan.setDueAt(Instant.now().plus(11, ChronoUnit.DAYS));
        activeLoan.setStatus("ACTIVE");
        activeLoan.setIssueCondition("GOOD");
        activeLoan.setReceiptNumber("LN-DEMO-0001");
        loanRepository.save(activeLoan);
        copy1.setStatus("ISSUED");
        copyRepository.save(copy1);

        Loan overdueLoan = new Loan();
        overdueLoan.setInstitutionId(inst.getId());
        overdueLoan.setBranchId(mainBranch.getId());
        overdueLoan.setCopyId(copy3.getId());
        overdueLoan.setMemberId(studentMember.getId());
        overdueLoan.setIssuedBy(librarian.getId());
        overdueLoan.setIssuedAt(Instant.now().minus(20, ChronoUnit.DAYS));
        overdueLoan.setDueAt(Instant.now().minus(4, ChronoUnit.DAYS));
        overdueLoan.setStatus("OVERDUE");
        overdueLoan.setIssueCondition("GOOD");
        overdueLoan.setReceiptNumber("LN-DEMO-0002");
        overdueLoan = loanRepository.save(overdueLoan);
        copy3.setStatus("ISSUED");
        copyRepository.save(copy3);

        Fine demoFine = new Fine();
        demoFine.setInstitutionId(inst.getId());
        demoFine.setBranchId(mainBranch.getId());
        demoFine.setMemberId(studentMember.getId());
        demoFine.setLoanId(overdueLoan.getId());
        demoFine.setFineType("OVERDUE");
        demoFine.setCurrency("INR");
        demoFine.setAmount(new BigDecimal("20.00"));
        demoFine.setStatus("UNPAID");
        demoFine.setDescription("Demo overdue fine (4 days)");
        fineRepository.save(demoFine);

        BookEdition ed1 = editionRepository.findById(copy1.getEditionId()).orElseThrow();
        Reservation res = new Reservation();
        res.setInstitutionId(inst.getId());
        res.setBranchId(mainBranch.getId());
        res.setTitleId(ed1.getTitleId());
        res.setMemberId(student2Member.getId());
        res.setStatus("WAITING");
        reservationRepository.save(res);

        Notification n = new Notification();
        n.setInstitutionId(inst.getId());
        n.setUserId(studentUser.getId());
        n.setEventType("LIBRARY_ANNOUNCEMENT");
        n.setTitle("Welcome to LibraryOS");
        n.setBody("Your digital membership card and catalog reservation services are active.");
        notificationRepository.save(n);

        log.info("Demo data seeded: 3 branches, 6 users, 5 titles, 10 copies, active/overdue loans, and fines.");
    }

    private Branch createBranch(UUID instId, String code, String name, String address, boolean isMain) {
        Branch b = new Branch();
        b.setInstitutionId(instId);
        b.setCode(code);
        b.setName(name);
        b.setAddress(address);
        b.setMain(isMain);
        return branchRepository.save(b);
    }

    private Department createDept(UUID instId, String code, String name) {
        Department d = new Department();
        d.setInstitutionId(instId);
        d.setCode(code);
        d.setName(name);
        return departmentRepository.save(d);
    }

    private Course createCourse(UUID deptId, String code, String name, int years) {
        Course c = new Course();
        c.setDepartmentId(deptId);
        c.setCode(code);
        c.setName(name);
        c.setDurationYears(years);
        return courseRepository.save(c);
    }

    private User createUser(UUID instId, UUID branchId, String email, String fullName, String roleCode) {
        User u = new User();
        u.setInstitutionId(instId);
        u.setPrimaryBranchId(branchId);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("LibraryOS@2026!"));
        u.setFullName(fullName);
        u.setStatus("ACTIVE");
        u.setEmailVerified(true);
        User saved = userRepository.save(u);

        Role r = roleRepository.findByCode(roleCode).orElseThrow();
        UserRole ur = new UserRole();
        ur.setUserId(saved.getId());
        ur.setRole(r);
        ur.setBranchId(branchId);
        userRoleRepository.save(ur);
        return saved;
    }

    private Member createMember(User u, UUID instId, UUID branchId, UUID deptId, UUID courseId, UUID ayId, String code, String type) {
        Member m = new Member();
        m.setUserId(u.getId());
        m.setInstitutionId(instId);
        m.setBranchId(branchId);
        m.setDepartmentId(deptId);
        m.setCourseId(courseId);
        m.setAcademicYearId(ayId);
        m.setMemberCode(code);
        m.setMemberType(type);
        m.setQrToken("LIBQR-" + code);
        m.setStatus("ACTIVE");
        Member saved = memberRepository.save(m);

        Membership ms = new Membership();
        ms.setMemberId(saved.getId());
        ms.setPlanName(type + "_ANNUAL");
        ms.setStartDate(LocalDate.now().minusMonths(1));
        ms.setEndDate(LocalDate.now().plusMonths(11));
        ms.setStatus("ACTIVE");
        membershipRepository.save(ms);
        return saved;
    }

    private void createPolicy(UUID instId, String memberType, String resourceType, int maxLoans, int days,
                              int maxRenew, int renewDays, int grace, String dailyFine, String maxFine, String maxUnpaid) {
        BorrowingPolicy p = new BorrowingPolicy();
        p.setInstitutionId(instId);
        p.setMemberType(memberType);
        p.setResourceType(resourceType);
        p.setMaxLoans(maxLoans);
        p.setLoanDurationDays(days);
        p.setMaxRenewals(maxRenew);
        p.setRenewalDurationDays(renewDays);
        p.setGracePeriodDays(grace);
        p.setDailyFineAmount(new BigDecimal(dailyFine));
        p.setMaxFineAmount(new BigDecimal(maxFine));
        p.setMaxUnpaidFineLimit(new BigDecimal(maxUnpaid));
        policyRepository.save(p);
    }

    private void createHoliday(UUID instId, LocalDate date, String name, boolean recurring) {
        Holiday h = new Holiday();
        h.setInstitutionId(instId);
        h.setHolidayDate(date);
        h.setName(name);
        h.setRecurringAnnual(recurring);
        holidayRepository.save(h);
    }

    private Shelf createShelf(UUID branchId, String rack, String shelf, String desc) {
        Shelf s = new Shelf();
        s.setBranchId(branchId);
        s.setRackCode(rack);
        s.setShelfCode(shelf);
        s.setDescription(desc);
        return shelfRepository.save(s);
    }

    private Category createCategory(UUID instId, String code, String name) {
        Category c = new Category();
        c.setInstitutionId(instId);
        c.setCode(code);
        c.setName(name);
        return categoryRepository.save(c);
    }

    private Publisher createPublisher(UUID instId, String name) {
        Publisher p = new Publisher();
        p.setInstitutionId(instId);
        p.setName(name);
        return publisherRepository.save(p);
    }

    private BookCopy seedBook(UUID instId, UUID branchId, UUID shelfId, UUID supplierId, UUID catId, UUID pubId,
                              String title, String subtitle, String authorName, String isbn13,
                              String dewey, String subject, int year, int pages, String acc1, String acc2) {
        Author author = authorRepository.findByInstitutionIdAndNameIgnoreCase(instId, authorName)
                .orElseGet(() -> {
                    Author a = new Author();
                    a.setInstitutionId(instId);
                    a.setName(authorName);
                    return authorRepository.save(a);
                });

        BookTitle bt = new BookTitle();
        bt.setInstitutionId(instId);
        bt.setCategoryId(catId);
        bt.setTitle(title);
        bt.setSubtitle(subtitle);
        bt.setDeweyCode(dewey);
        bt.setSubject(subject);
        bt.setKeywords(subject + " " + authorName);
        bt.setDescription("Enterprise catalog edition of " + title + " by " + authorName);
        bt.setAuthors(List.of(author));
        bt.setSearchText(authorName + " " + isbn13 + " " + subject);
        bt = titleRepository.save(bt);

        BookEdition be = new BookEdition();
        be.setTitleId(bt.getId());
        be.setPublisherId(pubId);
        be.setIsbn13(isbn13);
        be.setEditionLabel("Standard Edition");
        be.setPublicationYear(year);
        be.setPages(pages);
        be = editionRepository.save(be);

        BookCopy c1 = createCopy(instId, be.getId(), branchId, shelfId, supplierId, acc1);
        createCopy(instId, be.getId(), branchId, shelfId, supplierId, acc2);
        return c1;
    }

    private BookCopy createCopy(UUID instId, UUID editionId, UUID branchId, UUID shelfId, UUID supplierId, String acc) {
        BookCopy c = new BookCopy();
        c.setInstitutionId(instId);
        c.setEditionId(editionId);
        c.setBranchId(branchId);
        c.setShelfId(shelfId);
        c.setSupplierId(supplierId);
        c.setAccessionNumber(acc);
        c.setBarcode(acc);
        c.setQrCode("COPY:" + acc);
        c.setStatus("AVAILABLE");
        c.setPhysicalCondition("GOOD");
        c.setAcquisitionDate(LocalDate.now().minusMonths(2));
        c.setAcquisitionCost(new BigDecimal("1250.00"));
        return copyRepository.save(c);
    }
}
