package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatWaitingList;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SeatWaitingListRepository extends JpaRepository<SeatWaitingList, UUID> {
    List<SeatWaitingList> findByBranchIdAndStatusOrderByQueuedAtAsc(UUID branchId, String status);
    List<SeatWaitingList> findByMemberIdOrderByQueuedAtDesc(UUID memberId);
}
