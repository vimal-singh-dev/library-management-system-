package com.libraryos.circulation.repository;

import com.libraryos.circulation.domain.BorrowingPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BorrowingPolicyRepository extends JpaRepository<BorrowingPolicy, UUID> {
    List<BorrowingPolicy> findByInstitutionIdOrderByMemberTypeAscResourceTypeAsc(UUID institutionId);
    Optional<BorrowingPolicy> findByInstitutionIdAndMemberTypeAndResourceType(UUID institutionId, String memberType, String resourceType);
}
