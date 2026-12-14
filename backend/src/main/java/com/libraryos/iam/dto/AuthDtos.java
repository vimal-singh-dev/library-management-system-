package com.libraryos.iam.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public class AuthDtos {

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            @NotBlank @Size(min = 2, max = 160) String fullName,
            String phone,
            UUID branchId,
            String memberType
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            String mfaCode
    ) {}

    public record VerifyEmailRequest(@NotBlank String token) {}

    public record ForgotPasswordRequest(@NotBlank @Email String email) {}

    public record ResetPasswordRequest(@NotBlank String token, @NotBlank String newPassword) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {}

    public record MfaVerifyRequest(@NotBlank String secret, @NotBlank String code) {}

    public record MfaDisableRequest(@NotBlank String password, @NotBlank String code) {}

    public record UserProfileResponse(
            UUID id,
            UUID institutionId,
            UUID branchId,
            String email,
            String fullName,
            String phone,
            String status,
            boolean emailVerified,
            boolean mfaEnabled,
            Set<String> roles,
            Set<String> permissions
    ) {}

    public record AuthResult(
            boolean mfaRequired,
            UserProfileResponse user,
            String message
    ) {}

    public record MfaSetupResponse(String secret, String otpAuthUri) {}

    public record SessionDto(
            UUID id,
            String ipAddress,
            String userAgent,
            String createdAt,
            String expiresAt
    ) {}
}
