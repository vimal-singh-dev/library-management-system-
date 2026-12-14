package com.libraryos.membership.repository;

import com.libraryos.membership.domain.Membership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {
    List<Membership> findByMemberIdOrderByEndDateDesc(UUID memberId);
    Optional<Membership> findFirstByMemberIdAndStatusOrderByEndDateDesc(UUID memberId, String status);
}
