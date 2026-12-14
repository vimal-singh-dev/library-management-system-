package com.libraryos.iam.repository;

import com.libraryos.iam.domain.LoginHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, UUID> {
    Page<LoginHistory> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);
    List<LoginHistory> findTop5ByUserIdAndSuccessTrueOrderByCreatedAtDesc(UUID userId);
}
