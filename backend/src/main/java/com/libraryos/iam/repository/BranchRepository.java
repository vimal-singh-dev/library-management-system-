package com.libraryos.iam.repository;

import com.libraryos.iam.domain.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
    List<Branch> findByInstitutionIdOrderByIsMainDescNameAsc(UUID institutionId);
    Optional<Branch> findByInstitutionIdAndCode(UUID institutionId, String code);
    Optional<Branch> findFirstByInstitutionIdAndIsMainTrue(UUID institutionId);
}
