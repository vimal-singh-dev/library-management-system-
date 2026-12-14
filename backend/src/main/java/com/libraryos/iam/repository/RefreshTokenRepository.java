package com.libraryos.iam.repository;

import com.libraryos.iam.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);
    List<RefreshToken> findByUserIdAndRevokedAtIsNullAndExpiresAtAfter(UUID userId, Instant now);
    List<RefreshToken> findByFamilyIdAndRevokedAtIsNull(UUID familyId);
    List<RefreshToken> findByUserIdAndRevokedAtIsNull(UUID userId);
}
