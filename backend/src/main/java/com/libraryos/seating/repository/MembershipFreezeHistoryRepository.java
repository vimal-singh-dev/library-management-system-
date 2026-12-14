package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipFreezeHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface MembershipFreezeHistoryRepository extends JpaRepository<MembershipFreezeHistory, UUID> {
    List<MembershipFreezeHistory> findBySeatMembershipIdOrderByPerformedAtDesc(UUID seatMembershipId);
}
