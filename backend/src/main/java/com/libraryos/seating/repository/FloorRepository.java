package com.libraryos.seating.repository;

import com.libraryos.seating.domain.Floor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FloorRepository extends JpaRepository<Floor, UUID> {
    List<Floor> findByBuildingIdAndIsActiveTrueOrderByFloorNumberAsc(UUID buildingId);
    Optional<Floor> findByBuildingIdAndFloorNumber(UUID buildingId, int floorNumber);
}
