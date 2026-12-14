package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipRenewalHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface MembershipRenewalHistoryRepository extends JpaRepository<MembershipRenewalHistory, UUID> {
    List<MembershipRenewalHistory> findBySeatMembershipIdOrderByRenewedAtDesc(UUID seatMembershipId);
}
