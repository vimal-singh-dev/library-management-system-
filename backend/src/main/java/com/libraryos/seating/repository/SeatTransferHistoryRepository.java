package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatTransferHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SeatTransferHistoryRepository extends JpaRepository<SeatTransferHistory, UUID> {
    List<SeatTransferHistory> findByMemberIdOrderByTransferredAtDesc(UUID memberId);
    List<SeatTransferHistory> findByInstitutionIdOrderByTransferredAtDesc(UUID institutionId);
}
