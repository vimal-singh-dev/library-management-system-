package com.libraryos.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "libraryos")
public record LibraryOsProperties(
        Security security,
        Storage storage,
        Mail mail,
        Features features,
        Outbox outbox
) {
    public record Security(
            String jwtSecret,
            long accessTokenMinutes,
            long refreshTokenDays,
            boolean cookieSecure,
            String cookieSameSite,
            int maxFailedAttempts,
            long lockoutMinutes,
            List<String> corsAllowedOrigins,
            String mfaEncryptionKey,
            String webhookSecret
    ) {}

    public record Storage(
            String endpoint,
            String publicEndpoint,
            String accessKey,
            String secretKey,
            String bucket,
            String region
    ) {}

    public record Mail(
            String from,
            String frontendBaseUrl
    ) {}

    public record Features(
            boolean aiAssistantEnabled,
            boolean paymentLiveEnabled,
            boolean rfidHalEnabled,
            boolean seedDemoData
    ) {}

    public record Outbox(
            long pollIntervalMs,
            int maxRetries
    ) {}
}
