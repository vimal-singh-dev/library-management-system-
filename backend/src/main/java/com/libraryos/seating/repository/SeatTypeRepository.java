package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatTypeRepository extends JpaRepository<SeatType, UUID> {
    List<SeatType> findByInstitutionIdOrderByNameAsc(UUID institutionId);
    Optional<SeatType> findByInstitutionIdAndCode(UUID institutionId, String code);
}
