package com.libraryos.finance.service;

import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.util.HashUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class SandboxPaymentGatewayProvider implements PaymentGatewayProvider {

    private final LibraryOsProperties properties;

    public SandboxPaymentGatewayProvider(LibraryOsProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getProviderName() {
        return "SANDBOX";
    }

    @Override
    public GatewayOrderResult createOrder(UUID paymentId, BigDecimal amount, String currency, String receiptNumber) {
        String orderId = "order_sbx_" + paymentId.toString().substring(0, 12);
        return new GatewayOrderResult(orderId, "SANDBOX_MODE_READY");
    }

    @Override
    public boolean verifyWebhookSignature(String payload, String signatureHeader) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        String expected = HashUtils.hmacSha256Hex(properties.security().webhookSecret(), payload);
        return HashUtils.constantTimeEquals(expected, signatureHeader.trim());
    }
}
