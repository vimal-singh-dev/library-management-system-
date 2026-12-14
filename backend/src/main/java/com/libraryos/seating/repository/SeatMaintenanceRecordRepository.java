package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatMaintenanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SeatMaintenanceRecordRepository extends JpaRepository<SeatMaintenanceRecord, UUID> {
    List<SeatMaintenanceRecord> findBySeatIdOrderByStartedAtDesc(UUID seatId);
    List<SeatMaintenanceRecord> findByStatusInOrderByStartedAtDesc(List<String> statuses);
}
