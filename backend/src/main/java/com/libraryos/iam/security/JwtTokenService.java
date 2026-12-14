package com.libraryos.iam.security;

import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class JwtTokenService {

    private final SecretKey signingKey;
    private final long accessTokenMinutes;

    public JwtTokenService(LibraryOsProperties properties) {
        byte[] keyBytes = properties.security().jwtSecret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            keyBytes = Arrays.copyOf(keyBytes, 64);
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenMinutes = properties.security().accessTokenMinutes();
    }

    public String generateAccessToken(UserPrincipal principal) {
        Instant now = Instant.now();
        Instant exp = now.plus(accessTokenMinutes, ChronoUnit.MINUTES);
        return Jwts.builder()
                .subject(principal.getUserId().toString())
                .claim("email", principal.getEmail())
                .claim("name", principal.getFullName())
                .claim("inst", principal.getInstitutionId().toString())
                .claim("branch", principal.getBranchId() != null ? principal.getBranchId().toString() : null)
                .claim("tv", principal.getTokenVersion())
                .claim("roles", principal.getRoles())
                .claim("perms", principal.getPermissions())
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey)
                .compact();
    }

    public Claims parseAndValidate(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
