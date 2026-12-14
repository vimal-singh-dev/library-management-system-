package com.libraryos.membership.repository;

import com.libraryos.membership.domain.ReadingList;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReadingListRepository extends JpaRepository<ReadingList, UUID> {
    List<ReadingList> findByMemberIdOrderByCreatedAtDesc(UUID memberId);
    List<ReadingList> findByInstitutionIdAndIsPublicTrueOrderByCreatedAtDesc(UUID institutionId);
}
