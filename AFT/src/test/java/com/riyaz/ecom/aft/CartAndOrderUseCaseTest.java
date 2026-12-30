package com.riyaz.ecom.aft;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("cart-orders")
class CartAndOrderUseCaseTest {
    private static final String PASSWORD = "AFT-cart-Password-42!";
    private static String userId;
    private static String authorization;
    private static Long orderId;

    @BeforeAll
    static void setupUserAndLogin() throws Exception {
        String productId = configuredProductId();
        Assumptions.assumeTrue(productId != null && !productId.isBlank(),
                "Set AFT_PRODUCT_ID to run cart and order use cases");

        String email = "aft-cart-" + UUID.randomUUID() + "@example.invalid";
        HttpResponse<String> signup = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/signup",
                HttpTestClient.json(Map.of(
                        "name", "AFT Cart User",
                        "email", email,
                        "phoneNumber", "5550100199",
                        "password", PASSWORD
                ))
        );
        assertEquals(200, signup.statusCode());
        userId = HttpTestClient.parseJson(signup.body()).path("user").path("id").asText();

        HttpResponse<String> login = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/login",
                HttpTestClient.json(Map.of("email", email, "password", PASSWORD))
        );
        assertEquals(200, login.statusCode());
        authorization = login.headers().firstValue("Authorization").orElse(null);
        assertNotNull(authorization);
    }

    @AfterAll
    static void cleanup() throws Exception {
        if (userId != null) {
            HttpTestClient.send(AftConfig.AUTH_URL, "DELETE", "/users/" + userId, null);
        }
    }

    @Test
    void savedAddressCartCheckoutHistoryAndTrackingCanBeCompleted() throws Exception {
        HttpResponse<String> address = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/users/" + userId + "/addresses",
                HttpTestClient.json(Map.of(
                        "label", "AFT Home",
                        "addressLine1", "1 Test Street",
                        "addressLine2", "",
                        "city", "Testville",
                        "state", "Test",
                        "postalCode", "12345",
                        "country", "US",
                        "primaryAddress", true
                ))
        );
        assertEquals(201, address.statusCode());

        String productId = configuredProductId();
        HttpResponse<String> add = HttpTestClient.sendWithHeader(
                AftConfig.CART_URL, "POST", "/carts/" + userId + "/items",
                HttpTestClient.json(Map.of("productId", Long.parseLong(productId), "quantity", 2)),
                authorization
        );
        assertEquals(201, add.statusCode());
        JsonNode cart = HttpTestClient.parseJson(add.body());
        assertTrue(cart.path("items").isArray());
        assertTrue(cart.path("total").asDouble() >= 0.0);

        HttpResponse<String> checkout = HttpTestClient.sendWithHeader(
                AftConfig.ORDER_URL, "POST", "/orders/" + userId,
                HttpTestClient.json(Map.of(
                        "deliveryAddress", Map.of(
                                "addressLine1", "1 Test Street",
                                "addressLine2", "",
                                "city", "Testville",
                                "state", "Test",
                                "postalCode", "12345",
                                "country", "US"
                        ),
                        "paymentMethod", "CASH_ON_DELIVERY",
                        "customerName", "AFT Cart User",
                        "customerPhone", "5550100199",
                        "customerEmail", "aft@example.invalid"
                )),
                authorization
        );
        assertEquals(201, checkout.statusCode());
        JsonNode order = HttpTestClient.parseJson(checkout.body());
        orderId = order.path("orderId").asLong();
        assertTrue(orderId > 0);
        assertEquals("PROCESSING", order.path("status").asText());

        HttpResponse<String> history = HttpTestClient.sendWithHeader(
                AftConfig.ORDER_URL, "GET", "/orders/" + userId, null, authorization);
        assertEquals(200, history.statusCode());
        assertTrue(HttpTestClient.parseJson(history.body()).isArray());

        HttpResponse<String> tracking = HttpTestClient.sendWithHeader(
                AftConfig.ORDER_URL, "GET",
                "/orders/" + userId + "/" + orderId + "/tracking", null, authorization);
        assertEquals(200, tracking.statusCode());
        assertEquals("PROCESSING", HttpTestClient.parseJson(tracking.body()).path("status").asText());
    }

    private static String configuredProductId() {
        String productId = System.getProperty("aft.product.id");
        return productId == null || productId.isBlank()
                ? System.getenv("AFT_PRODUCT_ID")
                : productId;
    }
}
