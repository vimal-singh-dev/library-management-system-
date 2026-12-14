package com.libraryos.seating.repository;

import com.libraryos.seating.domain.FloorPlanObject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface FloorPlanObjectRepository extends JpaRepository<FloorPlanObject, UUID> {
    @Query("SELECT f FROM FloorPlanObject f WHERE f.floorPlanVersionId = :fpvId ORDER BY f.zIndex ASC")
    List<FloorPlanObject> findByFloorPlanVersionIdOrderByZIndexAsc(@Param("fpvId") UUID floorPlanVersionId);

    void deleteByFloorPlanVersionId(UUID floorPlanVersionId);
}
