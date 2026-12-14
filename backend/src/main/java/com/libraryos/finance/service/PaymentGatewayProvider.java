package com.libraryos.finance.service;

import java.math.BigDecimal;
import java.util.UUID;

public interface PaymentGatewayProvider {
    String getProviderName();
    GatewayOrderResult createOrder(UUID paymentId, BigDecimal amount, String currency, String receiptNumber);
    boolean verifyWebhookSignature(String payload, String signatureHeader);

    record GatewayOrderResult(String providerOrderId, String checkoutHint) {}
}
