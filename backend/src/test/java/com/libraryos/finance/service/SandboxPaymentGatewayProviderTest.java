package com.libraryos.finance.service;

import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.util.HashUtils;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SandboxPaymentGatewayProviderTest {

    @Test
    void verifiesValidAndTamperedHmacSignatures() {
        String secret = "sandbox-webhook-secret-test-1234";
        LibraryOsProperties props = new LibraryOsProperties(
                new LibraryOsProperties.Security("jwt-secret-long-enough-12345678901234", 15, 7, false, "Lax", 5, 15,
                        List.of(), "libraryos-mfa-32byte-aes-key-2026!", secret),
                null, null, null, null
        );
        SandboxPaymentGatewayProvider provider = new SandboxPaymentGatewayProvider(props);

        String payload = "{\"eventId\":\"evt_1\",\"orderId\":\"order_sbx_123\",\"status\":\"SUCCEEDED\"}";
        String validSig = HashUtils.hmacSha256Hex(secret, payload);

        assertThat(provider.verifyWebhookSignature(payload, validSig)).isTrue();
        assertThat(provider.verifyWebhookSignature(payload + " ", validSig)).isFalse();
        assertThat(provider.verifyWebhookSignature(payload, "tampered")).isFalse();
        assertThat(provider.verifyWebhookSignature(payload, null)).isFalse();

        var order = provider.createOrder(UUID.randomUUID(), new BigDecimal("25.00"), "INR", "RCP-1001");
        assertThat(order.providerOrderId()).startsWith("order_sbx_");
    }
}
