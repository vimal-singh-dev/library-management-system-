package com.libraryos.seating.repository;

import com.libraryos.seating.domain.AttendanceSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceSessionRepository extends JpaRepository<AttendanceSession, UUID> {
    Optional<AttendanceSession> findFirstByMemberIdAndStatus(UUID memberId, String status);
    List<AttendanceSession> findByBranchIdAndStatusOrderByCheckInAtDesc(UUID branchId, String status);
    List<AttendanceSession> findByBranchIdAndCheckInAtBetweenOrderByCheckInAtDesc(UUID branchId, Instant from, Instant to);
    List<AttendanceSession> findByMemberIdOrderByCheckInAtDesc(UUID memberId);
    long countByBranchIdAndStatus(UUID branchId, String status);
}
