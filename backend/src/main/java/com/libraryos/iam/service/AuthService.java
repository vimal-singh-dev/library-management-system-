package com.libraryos.iam.service;

import com.libraryos.iam.domain.*;
import com.libraryos.iam.dto.AuthDtos.*;
import com.libraryos.iam.repository.*;
import com.libraryos.iam.security.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.MemberProvisioningPort;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.HashUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final InstitutionRepository institutionRepository;
    private final BranchRepository branchRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthActionTokenRepository actionTokenRepository;
    private final MfaRecoveryCodeRepository recoveryCodeRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final JwtTokenService jwtTokenService;
    private final CookieAuthHelper cookieAuthHelper;
    private final CustomUserDetailsService userDetailsService;
    private final MfaService mfaService;
    private final AuditService auditService;
    private final OutboxPort outboxPort;
    private final MemberProvisioningPort memberProvisioningPort;
    private final LibraryOsProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            InstitutionRepository institutionRepository,
            BranchRepository branchRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuthActionTokenRepository actionTokenRepository,
            MfaRecoveryCodeRepository recoveryCodeRepository,
            LoginHistoryRepository loginHistoryRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator,
            JwtTokenService jwtTokenService,
            CookieAuthHelper cookieAuthHelper,
            CustomUserDetailsService userDetailsService,
            MfaService mfaService,
            AuditService auditService,
            OutboxPort outboxPort,
            MemberProvisioningPort memberProvisioningPort,
            LibraryOsProperties properties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.institutionRepository = institutionRepository;
        this.branchRepository = branchRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.actionTokenRepository = actionTokenRepository;
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
        this.jwtTokenService = jwtTokenService;
        this.cookieAuthHelper = cookieAuthHelper;
        this.userDetailsService = userDetailsService;
        this.mfaService = mfaService;
        this.auditService = auditService;
        this.outboxPort = outboxPort;
        this.memberProvisioningPort = memberProvisioningPort;
        this.properties = properties;
    }

    @Transactional
    public UserProfileResponse register(RegisterRequest req, HttpServletRequest httpReq) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_EXISTS", "An account with this email already exists.");
        }
        passwordPolicyValidator.validate(req.password());

        Institution inst = institutionRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "NO_INSTITUTION",
                        "No institution is configured."));
        Branch branch = req.branchId() != null
                ? branchRepository.findById(req.branchId()).orElseThrow(() -> new ResourceNotFoundException("Branch not found"))
                : branchRepository.findFirstByInstitutionIdAndIsMainTrue(inst.getId())
                        .orElseGet(() -> branchRepository.findByInstitutionIdOrderByIsMainDescNameAsc(inst.getId()).stream().findFirst()
                                .orElseThrow(() -> new ResourceNotFoundException("No branch configured")));

        String memberType = "FACULTY".equalsIgnoreCase(req.memberType()) ? "FACULTY" : "STUDENT";
        String roleCode = "FACULTY".equals(memberType) ? "FACULTY" : "STUDENT";
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Default role missing: " + roleCode));

        User user = new User();
        user.setInstitutionId(inst.getId());
        user.setPrimaryBranchId(branch.getId());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        user.setStatus("PENDING_VERIFICATION");
        user.setEmailVerified(false);
        User saved = userRepository.save(user);

        UserRole ur = new UserRole();
        ur.setUserId(saved.getId());
        ur.setRole(role);
        ur.setBranchId(branch.getId());
        userRoleRepository.save(ur);

        memberProvisioningPort.createPendingOrActiveMember(saved.getId(), inst.getId(), branch.getId(), memberType, false);

        String rawToken = generateOpaqueToken();
        AuthActionToken actionToken = new AuthActionToken();
        actionToken.setUserId(saved.getId());
        actionToken.setTokenType("EMAIL_VERIFICATION");
        actionToken.setTokenHash(HashUtils.sha256Hex(rawToken));
        actionToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        actionTokenRepository.save(actionToken);

        outboxPort.publish(
                inst.getId(),
                "USER",
                saved.getId().toString(),
                "REGISTRATION_VERIFICATION",
                "verify-" + saved.getId() + "-" + actionToken.getId(),
                Map.of(
                        "userId", saved.getId().toString(),
                        "email", saved.getEmail(),
                        "name", saved.getFullName(),
                        "token", rawToken,
                        "url", properties.mail().frontendBaseUrl() + "/verify-email?token=" + rawToken
                )
        );

        auditService.logWithContext(inst.getId(), branch.getId(), saved.getId(), saved.getEmail(),
                "USER_REGISTERED", "USER", saved.getId().toString(), clientIp(httpReq), Map.of("memberType", memberType));

        return toProfile(userDetailsService.buildPrincipal(saved), saved);
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AuthActionToken token = actionTokenRepository
                .findByTokenHashAndTokenType(HashUtils.sha256Hex(rawToken), "EMAIL_VERIFICATION")
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Verification token is invalid."));

        if (token.getConsumedAt() != null || token.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EXPIRED_TOKEN", "Verification token has expired or was already used.");
        }

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setEmailVerified(true);
        if ("PENDING_VERIFICATION".equals(user.getStatus())) {
            user.setStatus("ACTIVE");
        }
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        token.setConsumedAt(Instant.now());
        actionTokenRepository.save(token);
        auditService.logWithContext(user.getInstitutionId(), user.getPrimaryBranchId(), user.getId(), user.getEmail(),
                "EMAIL_VERIFIED", "USER", user.getId().toString(), null, Map.of());
    }

    @Transactional
    public AuthResult login(LoginRequest req, HttpServletRequest httpReq, HttpServletResponse httpRes) {
        String email = req.email().trim().toLowerCase();
        String ip = clientIp(httpReq);
        String ua = truncate(httpReq.getHeader("User-Agent"), 500);

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            recordLoginAttempt(null, email, false, "INVALID_CREDENTIALS", ip, ua, false);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password.");
        }

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            recordLoginAttempt(user.getId(), email, false, "ACCOUNT_LOCKED", ip, ua, true);
            throw new BusinessException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Account is temporarily locked due to repeated failed login attempts.");
        }

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= properties.security().maxFailedAttempts()) {
                user.setLockedUntil(Instant.now().plus(properties.security().lockoutMinutes(), ChronoUnit.MINUTES));
            }
            userRepository.save(user);
            recordLoginAttempt(user.getId(), email, false, "BAD_PASSWORD", ip, ua, attempts >= 3);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password.");
        }

        if ("DEACTIVATED".equals(user.getStatus())) {
            recordLoginAttempt(user.getId(), email, false, "DEACTIVATED", ip, ua, false);
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_DEACTIVATED", "Account has been deactivated.");
        }

        if (!user.isEmailVerified()) {
            recordLoginAttempt(user.getId(), email, false, "EMAIL_NOT_VERIFIED", ip, ua, false);
            throw new BusinessException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Please verify your email address before logging in.");
        }

        if (user.isMfaEnabled()) {
            if (req.mfaCode() == null || req.mfaCode().isBlank()) {
                return new AuthResult(true, null, "Multi-factor authentication code required.");
            }
            boolean validTotp = mfaService.verifyCode(user.getMfaSecretEncrypted(), req.mfaCode());
            boolean validRecovery = !validTotp && consumeRecoveryCode(user.getId(), req.mfaCode());
            if (!validTotp && !validRecovery) {
                recordLoginAttempt(user.getId(), email, false, "INVALID_MFA", ip, ua, true);
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_MFA", "Invalid MFA verification code.");
            }
        }

        boolean suspicious = detectSuspiciousIp(user.getId(), ip);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        recordLoginAttempt(user.getId(), email, true, null, ip, ua, suspicious);
        if (suspicious) {
            outboxPort.publish(
                    user.getInstitutionId(), "USER", user.getId().toString(), "SUSPICIOUS_LOGIN",
                    "sus-login-" + user.getId() + "-" + System.currentTimeMillis(),
                    Map.of("userId", user.getId().toString(), "email", user.getEmail(), "ip", ip, "userAgent", ua, "timestamp", Instant.now().toString())
            );
        }

        UserPrincipal principal = userDetailsService.buildPrincipal(user);
        issueTokenPair(principal, UUID.randomUUID(), ip, ua, httpRes);

        auditService.logWithContext(user.getInstitutionId(), user.getPrimaryBranchId(), user.getId(), user.getEmail(),
                "LOGIN_SUCCESS", "USER", user.getId().toString(), ip, Map.of("suspicious", suspicious));

        return new AuthResult(false, toProfile(principal, user), "Authenticated successfully.");
    }

    @Transactional
    public UserProfileResponse refresh(HttpServletRequest httpReq, HttpServletResponse httpRes) {
        String rawRefresh = cookieAuthHelper.readCookie(httpReq, CookieAuthHelper.REFRESH_COOKIE)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "MISSING_REFRESH_TOKEN", "Refresh token cookie missing."));

        RefreshToken existing = refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex(rawRefresh))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Invalid refresh token."));

        if (existing.getRevokedAt() != null) {
            // Token replay detected: revoke entire family!
            List<RefreshToken> familyTokens = refreshTokenRepository.findByFamilyIdAndRevokedAtIsNull(existing.getFamilyId());
            Instant now = Instant.now();
            familyTokens.forEach(t -> t.setRevokedAt(now));
            refreshTokenRepository.saveAll(familyTokens);
            cookieAuthHelper.clearAuthCookies(httpRes);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "TOKEN_REUSE_DETECTED",
                    "Refresh token reuse detected. All sessions in this family have been revoked.");
        }

        if (existing.getExpiresAt().isBefore(Instant.now())) {
            cookieAuthHelper.clearAuthCookies(httpRes);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "REFRESH_EXPIRED", "Refresh token expired.");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        UserPrincipal principal = userDetailsService.buildPrincipal(user);
        if (!principal.isEnabled()) {
            cookieAuthHelper.clearAuthCookies(httpRes);
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "Account is inactive.");
        }

        RefreshToken rotated = issueTokenPair(principal, existing.getFamilyId(), clientIp(httpReq), truncate(httpReq.getHeader("User-Agent"), 500), httpRes);
        existing.setRevokedAt(Instant.now());
        existing.setReplacedById(rotated.getId());
        refreshTokenRepository.save(existing);

        return toProfile(principal, user);
    }

    @Transactional
    public void logout(HttpServletRequest httpReq, HttpServletResponse httpRes) {
        cookieAuthHelper.readCookie(httpReq, CookieAuthHelper.REFRESH_COOKIE).ifPresent(raw ->
                refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex(raw)).ifPresent(rt -> {
                    rt.setRevokedAt(Instant.now());
                    refreshTokenRepository.save(rt);
                }));
        cookieAuthHelper.clearAuthCookies(httpRes);
    }

    @Transactional
    public void logoutAllDevices(UUID userId, HttpServletResponse httpRes) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        List<RefreshToken> activeTokens = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(userId);
        Instant now = Instant.now();
        activeTokens.forEach(t -> t.setRevokedAt(now));
        refreshTokenRepository.saveAll(activeTokens);
        if (httpRes != null) {
            cookieAuthHelper.clearAuthCookies(httpRes);
        }
        auditService.log("LOGOUT_ALL_DEVICES", "USER", userId.toString(), Map.of());
    }

    @Transactional(readOnly = true)
    public List<SessionDto> listActiveSessions(UUID userId) {
        return refreshTokenRepository.findByUserIdAndRevokedAtIsNullAndExpiresAtAfter(userId, Instant.now())
                .stream()
                .map(rt -> new SessionDto(rt.getId(), rt.getIpAddress(), rt.getUserAgent(),
                        rt.getCreatedAt().toString(), rt.getExpiresAt().toString()))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        RefreshToken token = refreshTokenRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        if (!token.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Cannot revoke another user's session.");
        }
        token.setRevokedAt(Instant.now());
        refreshTokenRepository.save(token);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest req) {
        userRepository.findByEmailIgnoreCase(req.email().trim()).ifPresent(user -> {
            String rawToken = generateOpaqueToken();
            AuthActionToken actionToken = new AuthActionToken();
            actionToken.setUserId(user.getId());
            actionToken.setTokenType("PASSWORD_RESET");
            actionToken.setTokenHash(HashUtils.sha256Hex(rawToken));
            actionToken.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
            actionTokenRepository.save(actionToken);

            outboxPort.publish(
                    user.getInstitutionId(), "USER", user.getId().toString(), "PASSWORD_RESET",
                    "pw-reset-" + user.getId() + "-" + actionToken.getId(),
                    Map.of("userId", user.getId().toString(), "email", user.getEmail(), "name", user.getFullName(), "token", rawToken)
            );
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        passwordPolicyValidator.validate(req.newPassword());
        AuthActionToken token = actionTokenRepository
                .findByTokenHashAndTokenType(HashUtils.sha256Hex(req.token()), "PASSWORD_RESET")
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Password reset token is invalid."));

        if (token.getConsumedAt() != null || token.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EXPIRED_TOKEN", "Password reset token expired.");
        }

        User user = userRepository.findById(token.getUserId()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setPasswordChangedAt(Instant.now());
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        token.setConsumedAt(Instant.now());
        actionTokenRepository.save(token);
        logoutAllDevices(user.getId(), null);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest req, HttpServletResponse res) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", "Current password is incorrect.");
        }
        passwordPolicyValidator.validate(req.newPassword());
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setPasswordChangedAt(Instant.now());
        userRepository.save(user);
        logoutAllDevices(userId, res);
    }

    public MfaSetupResponse setupMfa(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        String secret = mfaService.generateSecret();
        return new MfaSetupResponse(secret, mfaService.buildOtpAuthUri(user.getEmail(), secret));
    }

    @Transactional
    public List<String> enableMfa(UUID userId, MfaVerifyRequest req) {
        if (!mfaService.verifyRawCode(req.secret(), req.code())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_MFA_CODE", "Provided TOTP code did not verify.");
        }
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setMfaSecretEncrypted(mfaService.encrypt(req.secret()));
        user.setMfaEnabled(true);
        userRepository.save(user);

        recoveryCodeRepository.deleteByUserId(userId);
        List<String> plainCodes = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String code = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            plainCodes.add(code);
            MfaRecoveryCode rc = new MfaRecoveryCode();
            rc.setUserId(userId);
            rc.setCodeHash(HashUtils.sha256Hex(code));
            recoveryCodeRepository.save(rc);
        }
        auditService.log("MFA_ENABLED", "USER", userId.toString(), Map.of());
        return plainCodes;
    }

    @Transactional
    public void disableMfa(UUID userId, MfaDisableRequest req) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "Password verification failed.");
        }
        if (user.isMfaEnabled() && !mfaService.verifyCode(user.getMfaSecretEncrypted(), req.code())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_MFA_CODE", "Invalid TOTP code.");
        }
        user.setMfaEnabled(false);
        user.setMfaSecretEncrypted(null);
        userRepository.save(user);
        recoveryCodeRepository.deleteByUserId(userId);
        auditService.log("MFA_DISABLED", "USER", userId.toString(), Map.of());
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toProfile(userDetailsService.buildPrincipal(user), user);
    }

    private RefreshToken issueTokenPair(UserPrincipal principal, UUID familyId, String ip, String ua, HttpServletResponse httpRes) {
        String accessToken = jwtTokenService.generateAccessToken(principal);
        String rawRefresh = generateOpaqueToken();

        RefreshToken rt = new RefreshToken();
        rt.setUserId(principal.getUserId());
        rt.setFamilyId(familyId);
        rt.setTokenHash(HashUtils.sha256Hex(rawRefresh));
        rt.setExpiresAt(Instant.now().plus(properties.security().refreshTokenDays(), ChronoUnit.DAYS));
        rt.setIpAddress(ip);
        rt.setUserAgent(ua);
        RefreshToken saved = refreshTokenRepository.save(rt);

        cookieAuthHelper.writeAuthCookies(httpRes, accessToken, rawRefresh);
        return saved;
    }

    private boolean consumeRecoveryCode(UUID userId, String rawCode) {
        String hash = HashUtils.sha256Hex(rawCode.trim().toUpperCase());
        return recoveryCodeRepository.findByUserIdAndUsedAtIsNull(userId).stream()
                .filter(rc -> HashUtils.constantTimeEquals(rc.getCodeHash(), hash))
                .findFirst()
                .map(rc -> {
                    rc.setUsedAt(Instant.now());
                    recoveryCodeRepository.save(rc);
                    return true;
                })
                .orElse(false);
    }

    private boolean detectSuspiciousIp(UUID userId, String ip) {
        List<LoginHistory> recent = loginHistoryRepository.findTop5ByUserIdAndSuccessTrueOrderByCreatedAtDesc(userId);
        if (recent.isEmpty()) return false;
        return recent.stream().noneMatch(h -> Objects.equals(h.getIpAddress(), ip));
    }

    private void recordLoginAttempt(UUID userId, String email, boolean success, String reason, String ip, String ua, boolean suspicious) {
        LoginHistory lh = new LoginHistory();
        lh.setUserId(userId);
        lh.setEmailAttempted(email);
        lh.setSuccess(success);
        lh.setFailureReason(reason);
        lh.setIpAddress(ip);
        lh.setUserAgent(ua);
        lh.setSuspicious(suspicious);
        loginHistoryRepository.save(lh);
    }

    private UserProfileResponse toProfile(UserPrincipal principal, User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getInstitutionId(),
                user.getPrimaryBranchId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getStatus(),
                user.isEmailVerified(),
                user.isMfaEnabled(),
                principal.getRoles(),
                principal.getPermissions()
        );
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : req.getRemoteAddr();
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
