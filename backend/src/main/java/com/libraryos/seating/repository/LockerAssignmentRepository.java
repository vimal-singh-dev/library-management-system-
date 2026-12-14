package com.libraryos.seating.repository;

import com.libraryos.seating.domain.LockerAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LockerAssignmentRepository extends JpaRepository<LockerAssignment, UUID> {
    List<LockerAssignment> findByBranchIdAndStatus(UUID branchId, String status);
    Optional<LockerAssignment> findByBranchIdAndLockerCode(UUID branchId, String lockerCode);
}
