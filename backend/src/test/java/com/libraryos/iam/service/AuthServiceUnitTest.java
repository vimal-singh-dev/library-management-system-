package com.libraryos.iam.service;

import com.libraryos.iam.domain.*;
import com.libraryos.iam.dto.AuthDtos.*;
import com.libraryos.iam.repository.*;
import com.libraryos.iam.security.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.port.MemberProvisioningPort;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.HashUtils;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private AuthActionTokenRepository actionTokenRepository;
    @Mock private MfaRecoveryCodeRepository recoveryCodeRepository;
    @Mock private LoginHistoryRepository loginHistoryRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private CustomUserDetailsService userDetailsService;
    @Mock private AuditService auditService;
    @Mock private OutboxPort outboxPort;
    @Mock private MemberProvisioningPort memberProvisioningPort;

    private AuthService authService;
    private UUID instId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        LibraryOsProperties props = new LibraryOsProperties(
                new LibraryOsProperties.Security(
                        "jwt-secret-key-min-64-bytes-long-for-hmac-signing-tests-2026!!",
                        15, 7, false, "Lax", 5, 15,
                        List.of("http://localhost:3000"),
                        "libraryos-mfa-32byte-aes-key-2026!",
                        "webhook-secret"),
                null,
                new LibraryOsProperties.Mail("noreply@libraryos.local", "http://localhost:3000"),
                null, null
        );
        authService = new AuthService(
                userRepository, roleRepository, userRoleRepository, institutionRepository, branchRepository,
                refreshTokenRepository, actionTokenRepository, recoveryCodeRepository, loginHistoryRepository,
                passwordEncoder, new PasswordPolicyValidator(), new JwtTokenService(props),
                new CookieAuthHelper(props), userDetailsService, new MfaService(props),
                auditService, outboxPort, memberProvisioningPort, props
        );
        instId = UUID.randomUUID();
        userId = UUID.randomUUID();
    }

    @Test
    void locksAccountAfterFiveFailedLogins() {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", userId);
        u.setInstitutionId(instId);
        u.setEmail("student@libraryos.local");
        u.setPasswordHash("encoded");
        u.setFailedLoginAttempts(4);
        u.setStatus("ACTIVE");
        u.setEmailVerified(true);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(req.getRemoteAddr()).thenReturn("127.0.0.1");
        when(userRepository.findByEmailIgnoreCase("student@libraryos.local")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("Wrong@1234!", "encoded")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("student@libraryos.local", "Wrong@1234!", null), req, res))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Invalid email or password");

        assertThat(u.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(u.getLockedUntil()).isAfter(Instant.now());
    }

    @Test
    void revokesEntireTokenFamilyOnRefreshTokenReplay() {
        UUID familyId = UUID.randomUUID();
        RefreshToken reused = new RefreshToken();
        reused.setUserId(userId);
        reused.setFamilyId(familyId);
        reused.setRevokedAt(Instant.now().minusSeconds(60));
        reused.setExpiresAt(Instant.now().plusSeconds(3600));

        RefreshToken sibling = new RefreshToken();
        sibling.setUserId(userId);
        sibling.setFamilyId(familyId);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(req.getCookies()).thenReturn(new Cookie[]{new Cookie(CookieAuthHelper.REFRESH_COOKIE, "raw-reused-token")});
        when(refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex("raw-reused-token"))).thenReturn(Optional.of(reused));
        when(refreshTokenRepository.findByFamilyIdAndRevokedAtIsNull(familyId)).thenReturn(List.of(sibling));

        assertThatThrownBy(() -> authService.refresh(req, res))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("reuse detected");

        assertThat(sibling.getRevokedAt()).isNotNull();
        verify(refreshTokenRepository).saveAll(List.of(sibling));
    }

    @Test
    void logsInActiveVerifiedUserAndIssuesTokenCookies() {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", userId);
        u.setInstitutionId(instId);
        u.setEmail("student@libraryos.local");
        u.setFullName("Aarav Patel");
        u.setPasswordHash("encoded");
        u.setStatus("ACTIVE");
        u.setEmailVerified(true);

        UserPrincipal principal = new UserPrincipal(
                userId, instId, UUID.randomUUID(), "student@libraryos.local",
                "Aarav Patel", "encoded", true, 0, Set.of("STUDENT"), Set.of("CATALOG_READ"));

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(req.getRemoteAddr()).thenReturn("127.0.0.1");
        when(userRepository.findByEmailIgnoreCase("student@libraryos.local")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("LibraryOS@2026!", "encoded")).thenReturn(true);
        when(loginHistoryRepository.findTop5ByUserIdAndSuccessTrueOrderByCreatedAtDesc(userId)).thenReturn(List.of());
        when(userDetailsService.buildPrincipal(u)).thenReturn(principal);
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> {
            RefreshToken rt = inv.getArgument(0);
            ReflectionTestUtils.setField(rt, "id", UUID.randomUUID());
            return rt;
        });

        AuthResult result = authService.login(new LoginRequest("student@libraryos.local", "LibraryOS@2026!", null), req, res);
        assertThat(result.mfaRequired()).isFalse();
        assertThat(result.user().email()).isEqualTo("student@libraryos.local");
        verify(res, atLeast(2)).addHeader(eq("Set-Cookie"), anyString());
    }
}
