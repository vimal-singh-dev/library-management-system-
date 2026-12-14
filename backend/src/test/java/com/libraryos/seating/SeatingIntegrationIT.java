package com.libraryos.seating;

import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.repository.*;
import com.libraryos.seating.service.FloorPlanService;
import com.libraryos.seating.service.SeatAllocationEngine;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "libraryos.features.seed-demo-data=true",
        "spring.task.scheduling.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
class SeatingIntegrationIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("libraryos_seating_it")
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
    @Autowired private SeatRepository seatRepository;
    @Autowired private SeatAllocationEngine allocationEngine;
    @Autowired private FloorPlanService floorPlanService;

    @Test
    void enforcesGistNonOverlappingBookingConstraintAndUnauthorizedCheck() throws Exception {
        mockMvc.perform(get("/api/v1/seats"))
                .andExpect(status().isUnauthorized());

        User lib = userRepository.findByEmailIgnoreCase("librarian@libraryos.local").orElseThrow();
        UserPrincipal p = new UserPrincipal(
                lib.getId(), lib.getInstitutionId(), lib.getPrimaryBranchId(), lib.getEmail(), "h",
                lib.getFullName(), true, 0, Set.of("LIBRARIAN"),
                Set.of("SEAT_MANAGE", "ATTENDANCE_MANAGE", "MEMBERSHIP_BILLING", "FLOOR_PLAN_DESIGN")
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));

        try {
            Seat a02 = seatRepository.findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(lib.getPrimaryBranchId())
                    .stream().filter(s -> "A02".equals(s.getSeatNumber())).findFirst().orElseThrow();
            Member student = memberRepository.findByInstitutionIdAndMemberCode(lib.getInstitutionId(), "STU-2026-101").orElseThrow();

            Instant s = Instant.now().plus(1, ChronoUnit.DAYS);
            Instant e = s.plus(3, ChronoUnit.DAYS);
            SeatAllocation first = allocationEngine.assignSeat(a02.getId(), new AssignSeatRequest(student.getId(), null, null, "DAILY", s, e));
            assertThat(first.getId()).isNotNull();

            assertThatThrownBy(() -> allocationEngine.assignSeat(a02.getId(), new AssignSeatRequest(student.getId(), null, null, "DAILY", s, e)))
                    .isInstanceOf(ConflictException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
