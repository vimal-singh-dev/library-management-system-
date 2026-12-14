package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatingZone;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatingZoneRepository extends JpaRepository<SeatingZone, UUID> {
    List<SeatingZone> findByReadingRoomIdOrderByNameAsc(UUID readingRoomId);
    Optional<SeatingZone> findByReadingRoomIdAndCode(UUID readingRoomId, String code);
}
