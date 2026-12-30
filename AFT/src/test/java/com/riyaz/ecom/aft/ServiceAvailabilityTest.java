package com.riyaz.ecom.aft;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("service-readiness")
class ServiceAvailabilityTest {
    private static final Set<String> REQUIRED_SERVICES = Set.of(
            "USERAUTHSERVICE", "PRODUCTSERVICE", "PAYMENTSERVICE", "NOTIFICATIONSERVICE");
    private static Set<String> registered;

    @BeforeAll
    static void waitForImplementedServicesToRegister() throws InterruptedException {
        long deadline = Instant.now().plusSeconds(AftConfig.EUREKA_WAIT_SECONDS).toEpochMilli();
        registered = Set.of();
        String lastFailure = "Eureka has not responded yet";

        do {
            try {
                HttpResponse<String> response = HttpTestClient.get(AftConfig.EUREKA_URL, "/eureka/apps");
                if (response.statusCode() == 200) {
                    registered = registeredServices(HttpTestClient.parseJson(response.body()));
                    if (registered.containsAll(REQUIRED_SERVICES)) {
                        return;
                    }
                    lastFailure = "Registered services: " + registered;
                } else {
                    lastFailure = "Eureka returned HTTP " + response.statusCode() + ": " + response.body();
                }
            } catch (IOException e) {
                lastFailure = e.getMessage();
            }
            Thread.sleep(2000);
        } while (Instant.now().toEpochMilli() < deadline);

        throw new AssertionError("Eureka did not register all required services within "
                + AftConfig.EUREKA_WAIT_SECONDS + " seconds. Missing: "
                + difference(REQUIRED_SERVICES, registered) + ". Last status: " + lastFailure);
    }

    @Test
    void allImplementedServicesRegisterWithEureka() {
        assertTrue(registered.containsAll(REQUIRED_SERVICES),
                "Missing Eureka registrations: " + difference(REQUIRED_SERVICES, registered));
    }

    @Test
    void authenticationApiRespondsAndRejectsMissingToken() throws Exception {
        HttpResponse<String> response = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/validateToken", null);

        assertEquals(401, response.statusCode(),
                "Auth API should be reachable and reject token validation without a bearer token");
    }

    @Test
    void productCatalogCanListProducts() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(AftConfig.CATALOG_URL, "/products");

        assertEquals(200, response.statusCode(), "Product Catalog must serve the product listing API");
        assertTrue(HttpTestClient.parseJson(response.body()).isArray(),
                "Product listing response must be a JSON array");
    }

    @Test
    void paymentApiRouteIsReachableWithoutCreatingAPayment() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(AftConfig.PAYMENT_URL, "/payment");

        assertEquals(405, response.statusCode(),
                "Payment API should expose POST /payment; GET must be rejected without creating a payment");
    }

    @Test
    void notificationHttpServerResponds() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(AftConfig.NOTIFICATION_URL, "/");

        assertEquals(404, response.statusCode(),
                "Notification has no root route; an HTTP 404 confirms its server is responding");
    }

    private static Set<String> registeredServices(JsonNode registry) {
        Set<String> names = new HashSet<>();
        JsonNode apps = registry.path("applications").path("application");
        if (apps.isArray()) {
            apps.forEach(app -> addName(names, app.path("name").asText()));
        } else if (apps.isObject()) {
            addName(names, apps.path("name").asText());
        }
        return names;
    }

    private static void addName(Set<String> names, String name) {
        if (!name.isBlank()) {
            names.add(name.toUpperCase(Locale.ROOT));
        }
    }

    private static Set<String> difference(Set<String> expected, Set<String> actual) {
        Set<String> missing = new HashSet<>(expected);
        missing.removeAll(actual);
        return missing;
    }
}
