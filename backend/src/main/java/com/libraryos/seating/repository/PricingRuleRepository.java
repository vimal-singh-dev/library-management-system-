package com.libraryos.seating.repository;

import com.libraryos.seating.domain.PricingRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PricingRuleRepository extends JpaRepository<PricingRule, UUID> {
    List<PricingRule> findByInstitutionIdAndIsActiveTrueOrderByNameAsc(UUID institutionId);
    Optional<PricingRule> findByCodeIgnoreCaseAndIsActiveTrue(String code);
}
