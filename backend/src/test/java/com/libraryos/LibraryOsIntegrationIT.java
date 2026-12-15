package com.libraryos;

import com.libraryos.catalog.service.CatalogService;
import com.libraryos.circulation.service.CirculationService;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.reservation.service.ReservationService;
import com.libraryos.shared.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "libraryos.features.seed-demo-data=true",
        "spring.task.scheduling.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
class LibraryOsIntegrationIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("libraryos_it")
            .withUsername("libraryos")
            .withPassword("libraryos_test");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private CatalogService catalogService;
    @Autowired private CirculationService circulationService;
    @Autowired private ReservationService reservationService;

    @Test
    void flywayAndCatalogFtsSearchWorkAgainstRealPostgres() {
        var page = catalogService.searchCatalog("Designing Data", null, null, null, null, null, false, PageRequest.of(0, 10));
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(1);
        assertThat(page.getContent().get(0).title()).contains("Designing Data-Intensive Applications");
    }

    @Test
    void protectsPrivateEndpointsAndAllowsPublicCatalog() throws Exception {
        mockMvc.perform(get("/api/v1/books")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/loans/issue").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/loans/issue").with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void preventsDoubleIssuanceUnderConcurrentRequests() throws Exception {
        User librarian = userRepository.findByEmailIgnoreCase("librarian@libraryos.local").orElseThrow();
        User student = userRepository.findByEmailIgnoreCase("student@libraryos.local").orElseThrow();
        var member = memberRepository.findByUserId(student.getId()).orElseThrow();

        UserPrincipal libPrincipal = new UserPrincipal(
                librarian.getId(), librarian.getInstitutionId(), librarian.getPrimaryBranchId(),
                librarian.getEmail(), librarian.getFullName(), librarian.getPasswordHash(),
                true, 0, Set.of("LIBRARIAN"), Set.of("CIRCULATION_ISSUE", "CIRCULATION_RETURN"));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);

        Callable<Boolean> attempt = () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(libPrincipal, null, libPrincipal.getAuthorities()));
            try {
                gate.await();
                circulationService.issueBook("ACC-2026-0007", member.getId(), "concurrent test");
                return true;
            } catch (Exception e) {
                return false;
            } finally {
                SecurityContextHolder.clearContext();
            }
        };

        Future<Boolean> f1 = pool.submit(attempt);
        Future<Boolean> f2 = pool.submit(attempt);
        gate.countDown();

        int successes = (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0);
        pool.shutdown();

        assertThat(successes).isEqualTo(1);
    }
}
