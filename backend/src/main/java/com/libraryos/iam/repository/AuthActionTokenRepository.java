package com.libraryos.iam.repository;

import com.libraryos.iam.domain.AuthActionToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AuthActionTokenRepository extends JpaRepository<AuthActionToken, UUID> {
    Optional<AuthActionToken> findByTokenHashAndTokenType(String tokenHash, String tokenType);
}
