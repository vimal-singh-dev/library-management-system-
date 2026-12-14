package com.libraryos.seating.repository;

import com.libraryos.seating.domain.FloorPlanVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FloorPlanVersionRepository extends JpaRepository<FloorPlanVersion, UUID> {
    List<FloorPlanVersion> findByFloorPlanIdOrderByVersionNumberDesc(UUID floorPlanId);
    Optional<FloorPlanVersion> findTopByFloorPlanIdOrderByVersionNumberDesc(UUID floorPlanId);
    Optional<FloorPlanVersion> findByFloorPlanIdAndStatus(UUID floorPlanId, String status);
}
