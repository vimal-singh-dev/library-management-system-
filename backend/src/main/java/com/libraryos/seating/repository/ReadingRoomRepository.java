package com.libraryos.seating.repository;

import com.libraryos.seating.domain.ReadingRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReadingRoomRepository extends JpaRepository<ReadingRoom, UUID> {
    List<ReadingRoom> findByFloorIdAndIsActiveTrueOrderByNameAsc(UUID floorId);
    Optional<ReadingRoom> findByFloorIdAndCode(UUID floorId, String code);
}
