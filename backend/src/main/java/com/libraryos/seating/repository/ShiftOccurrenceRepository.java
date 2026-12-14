package com.libraryos.seating.repository;

import com.libraryos.seating.domain.ShiftOccurrence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftOccurrenceRepository extends JpaRepository<ShiftOccurrence, UUID> {
    Optional<ShiftOccurrence> findByShiftIdAndOccurrenceDate(UUID shiftId, LocalDate occurrenceDate);
    List<ShiftOccurrence> findByShiftIdAndOccurrenceDateBetween(UUID shiftId, LocalDate from, LocalDate to);
}
