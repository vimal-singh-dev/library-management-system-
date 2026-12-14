package com.libraryos.iam.repository;

import com.libraryos.iam.domain.MfaRecoveryCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MfaRecoveryCodeRepository extends JpaRepository<MfaRecoveryCode, UUID> {
    List<MfaRecoveryCode> findByUserIdAndUsedAtIsNull(UUID userId);
    void deleteByUserId(UUID userId);
}
