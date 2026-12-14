package com.libraryos.membership.repository;

import com.libraryos.membership.domain.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {
    Optional<Member> findByUserId(UUID userId);
    Optional<Member> findByInstitutionIdAndMemberCode(UUID institutionId, String memberCode);
    Optional<Member> findByQrToken(String qrToken);

    @Query("""
            SELECT m FROM Member m
            WHERE m.institutionId = :instId
              AND (:branchId IS NULL OR m.branchId = :branchId)
              AND (:status IS NULL OR m.status = :status)
              AND (:q IS NULL OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY m.createdAt DESC
            """)
    Page<Member> searchMembers(
            @Param("instId") UUID institutionId,
            @Param("branchId") UUID branchId,
            @Param("status") String status,
            @Param("q") String query,
            Pageable pageable
    );
}
