package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipCard;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipCardRepository extends JpaRepository<MembershipCard, UUID> {
    List<MembershipCard> findByMemberIdOrderByIssuedAtDesc(UUID memberId);
    List<MembershipCard> findByInstitutionIdOrderByIssuedAtDesc(UUID institutionId);
    Optional<MembershipCard> findByQrToken(String qrToken);
    Optional<MembershipCard> findByCardNumber(String cardNumber);
    List<MembershipCard> findBySeatMembershipIdAndStatus(UUID seatMembershipId, String status);
}
