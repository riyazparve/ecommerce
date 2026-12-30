package com.riyaz.ecom.aft;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("payment")
class PaymentUseCaseTest {
    @Test
    void sandboxPaymentLinkCanBeCreatedWhenExplicitlyEnabled() throws Exception {
        Assumptions.assumeTrue(Boolean.parseBoolean(
                        AftConfig.value("aft.payment.sandbox.enabled", "AFT_PAYMENT_SANDBOX_ENABLED", "false")),
                "Payment creation is disabled by default; enable only with sandbox provider credentials");

        long amount = Long.parseLong(AftConfig.value("aft.payment.amount", "AFT_PAYMENT_AMOUNT", "100"));
        String request = HttpTestClient.json(Map.of(
                "orderId", "aft-" + UUID.randomUUID(),
                "amount", amount,
                "customerPhone", "5550100199",
                "customerName", "AFT Test User",
                "customerEmail", "aft-" + UUID.randomUUID() + "@example.invalid"));
        HttpResponse<String> response = HttpTestClient.send(
                AftConfig.PAYMENT_URL, "POST", "/payment", request);

        assertEquals(200, response.statusCode(),
                "Payment sandbox should return a payment link for a valid test request");
        assertTrue(response.body().trim().startsWith("https://"),
                "Payment service should return an HTTPS provider link");
    }
}
