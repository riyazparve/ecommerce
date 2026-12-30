package com.riyaz.ecom.paymentservice.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StripeWebhookControllerTest {
    @Test
    void rejectsUnsignedWebhookWhenSecretIsConfigured() {
        StripeWebhookController controller = new StripeWebhookController("whsec_test");

        var response = controller.respondToEvents("{\"type\":\"checkout.session.completed\"}", null);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void rejectsWebhookWhenWebhookSecretIsNotConfigured() {
        StripeWebhookController controller = new StripeWebhookController("");

        var response = controller.respondToEvents("{\"type\":\"checkout.session.completed\"}", "signature");

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }
}
