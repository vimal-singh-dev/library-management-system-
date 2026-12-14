package com.libraryos.seating.repository;

import com.libraryos.seating.domain.AttendanceCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AttendanceCorrectionRepository extends JpaRepository<AttendanceCorrection, UUID> {
    List<AttendanceCorrection> findByAttendanceSessionIdOrderByCorrectedAtDesc(UUID attendanceSessionId);
}
