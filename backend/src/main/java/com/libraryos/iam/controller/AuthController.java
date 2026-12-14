package com.libraryos.iam.controller;

import com.libraryos.iam.domain.LoginHistory;
import com.libraryos.iam.dto.AuthDtos.*;
import com.libraryos.iam.repository.LoginHistoryRepository;
import com.libraryos.iam.service.AuthService;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final LoginHistoryRepository loginHistoryRepository;

    public AuthController(AuthService authService, LoginHistoryRepository loginHistoryRepository) {
        this.authService = authService;
        this.loginHistoryRepository = loginHistoryRepository;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken(), "headerName", csrfToken.getHeaderName());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfileResponse register(@Valid @RequestBody RegisterRequest req, HttpServletRequest httpReq) {
        return authService.register(req, httpReq);
    }

    @PostMapping("/verify-email")
    public Map<String, String> verifyEmail(@Valid @RequestBody VerifyEmailRequest req) {
        authService.verifyEmail(req.token());
        return Map.of("message", "Email verified successfully.");
    }

    @PostMapping("/login")
    public AuthResult login(@Valid @RequestBody LoginRequest req, HttpServletRequest httpReq, HttpServletResponse httpRes) {
        return authService.login(req, httpReq, httpRes);
    }

    @PostMapping("/refresh")
    public UserProfileResponse refresh(HttpServletRequest httpReq, HttpServletResponse httpRes) {
        return authService.refresh(httpReq, httpRes);
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpServletRequest httpReq, HttpServletResponse httpRes) {
        authService.logout(httpReq, httpRes);
        return Map.of("message", "Logged out.");
    }

    @PostMapping("/logout-all")
    public Map<String, String> logoutAll(HttpServletResponse httpRes) {
        var principal = SecurityUtils.requirePrincipal();
        authService.logoutAllDevices(principal.getUserId(), httpRes);
        return Map.of("message", "All active sessions revoked.");
    }

    @GetMapping("/me")
    public UserProfileResponse me() {
        var principal = SecurityUtils.requirePrincipal();
        return authService.getProfile(principal.getUserId());
    }

    @GetMapping("/sessions")
    public List<SessionDto> sessions() {
        var principal = SecurityUtils.requirePrincipal();
        return authService.listActiveSessions(principal.getUserId());
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeSession(@PathVariable UUID sessionId) {
        var principal = SecurityUtils.requirePrincipal();
        authService.revokeSession(principal.getUserId(), sessionId);
    }

    @GetMapping("/login-history")
    public Page<LoginHistory> loginHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var principal = SecurityUtils.requirePrincipal();
        return loginHistoryRepository.findByUserIdOrderByCreatedAtDesc(
                principal.getUserId(), PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping("/forgot-password")
    public Map<String, String> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        authService.forgotPassword(req);
        return Map.of("message", "If an account exists for that email, reset instructions have been queued.");
    }

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        authService.resetPassword(req);
        return Map.of("message", "Password reset successfully.");
    }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@Valid @RequestBody ChangePasswordRequest req, HttpServletResponse res) {
        var principal = SecurityUtils.requirePrincipal();
        authService.changePassword(principal.getUserId(), req, res);
        return Map.of("message", "Password changed and sessions invalidated.");
    }

    @PostMapping("/mfa/setup")
    public MfaSetupResponse setupMfa() {
        var principal = SecurityUtils.requirePrincipal();
        return authService.setupMfa(principal.getUserId());
    }

    @PostMapping("/mfa/enable")
    public Map<String, Object> enableMfa(@Valid @RequestBody MfaVerifyRequest req) {
        var principal = SecurityUtils.requirePrincipal();
        List<String> recoveryCodes = authService.enableMfa(principal.getUserId(), req);
        return Map.of("mfaEnabled", true, "recoveryCodes", recoveryCodes);
    }

    @PostMapping("/mfa/disable")
    public Map<String, Object> disableMfa(@Valid @RequestBody MfaDisableRequest req) {
        var principal = SecurityUtils.requirePrincipal();
        authService.disableMfa(principal.getUserId(), req);
        return Map.of("mfaEnabled", false);
    }
}
