package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipPlanRepository extends JpaRepository<MembershipPlan, UUID> {
    List<MembershipPlan> findByInstitutionIdAndIsActiveTrueOrderByBaseFeeAsc(UUID institutionId);
    Optional<MembershipPlan> findByInstitutionIdAndCode(UUID institutionId, String code);
}
