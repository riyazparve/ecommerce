package com.riyaz.ecom.aft;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;

import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("user-management")
@TestMethodOrder(OrderAnnotation.class)
class UserManagementUseCaseTest {
    private static final String PASSWORD = "AFT-test-Password-42!";
    private static String email;
    private static String userId;

    @BeforeAll
    static void createFreshUser() throws Exception {
        email = "aft-" + UUID.randomUUID() + "@example.invalid";
        String signup = HttpTestClient.json(Map.of(
                "name", "AFT Test User",
                "email", email,
                "phoneNumber", "5550100199",
                "password", PASSWORD));
        HttpResponse<String> response = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/signup", signup);

        assertEquals(200, response.statusCode(), "A new user should be registered successfully");
        JsonNode user = HttpTestClient.parseJson(response.body()).path("user");
        assertEquals(email, user.path("email").asText());
        assertFalse(user.path("id").asText().isBlank(), "Signup response should contain the user ID");
        userId = user.path("id").asText();
    }

    @AfterAll
    static void removeTestUser() throws Exception {
        if (userId == null) {
            return;
        }
        HttpResponse<String> response = HttpTestClient.send(
                AftConfig.AUTH_URL, "DELETE", "/users/" + userId, null);
        assertEquals(204, response.statusCode(), "AFT must remove its test user after the suite");
    }

    @Test
    @Order(1)
    void registrationRejectsAnExistingEmail() throws Exception {
        String duplicateSignup = HttpTestClient.json(Map.of(
                "name", "Duplicate AFT User",
                "email", email,
                "phoneNumber", "5550100199",
                "password", PASSWORD));

        HttpResponse<String> response = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/signup", duplicateSignup);

        assertEquals(400, response.statusCode(), "Registration must reject duplicate email addresses");
    }

    @Test
    @Order(2)
    void profileCanBeReadAndUpdated() throws Exception {
        HttpResponse<String> read = HttpTestClient.get(AftConfig.AUTH_URL, "/users/" + userId);
        assertEquals(200, read.statusCode());
        assertEquals(email, HttpTestClient.parseJson(read.body()).path("email").asText());

        HttpResponse<String> update = HttpTestClient.send(
                AftConfig.AUTH_URL, "PATCH", "/users/" + userId,
                HttpTestClient.json(Map.of("name", "AFT Updated User")));
        assertEquals(200, update.statusCode());
        assertEquals("AFT Updated User", HttpTestClient.parseJson(update.body()).path("name").asText());
    }

    @Test
    @Order(3)
    void passwordResetRequestDoesNotRevealWhetherAnAccountExists() throws Exception {
        HttpResponse<String> knownAccount = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/password-reset/request",
                HttpTestClient.json(Map.of("email", email)));
        HttpResponse<String> unknownAccount = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/password-reset/request",
                HttpTestClient.json(Map.of("email", "missing-" + UUID.randomUUID() + "@example.invalid")));

        assertEquals(202, knownAccount.statusCode());
        assertEquals(202, unknownAccount.statusCode());
    }

    @Test
    @Order(4)
    void loginTokenValidationAndLogoutCompleteTheSessionLifecycle() throws Exception {
        HttpResponse<String> login = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/login",
                HttpTestClient.json(Map.of("email", email, "password", PASSWORD)));
        assertEquals(200, login.statusCode(), "The new user should be able to log in");
        String authorization = login.headers().firstValue("Authorization").orElse(null);
        assertNotNull(authorization, "Login must return a bearer token");
        assertTrue(authorization.startsWith("Bearer "), "Login must return a bearer token");

        HttpResponse<String> validToken = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/validateToken", null);
        assertEquals(401, validToken.statusCode(),
                "Validation without the login token must be unauthorized");

        HttpResponse<String> validate = HttpTestClient.sendWithHeader(
                AftConfig.AUTH_URL, "POST", "/auth/validateToken", null, authorization);
        assertEquals(200, validate.statusCode());
        assertTrue(HttpTestClient.parseJson(validate.body()).asBoolean());

        HttpResponse<String> logout = HttpTestClient.sendWithHeader(
                AftConfig.AUTH_URL, "POST", "/auth/logout", null, authorization);
        assertEquals(200, logout.statusCode());

        HttpResponse<String> invalidated = HttpTestClient.sendWithHeader(
                AftConfig.AUTH_URL, "POST", "/auth/validateToken", null, authorization);
        assertEquals(200, invalidated.statusCode());
        assertFalse(HttpTestClient.parseJson(invalidated.body()).asBoolean(),
                "A logged-out token must no longer validate");

        HttpResponse<String> badPassword = HttpTestClient.send(
                AftConfig.AUTH_URL, "POST", "/auth/login",
                HttpTestClient.json(Map.of("email", email, "password", "incorrect")));
        assertEquals(401, badPassword.statusCode());
    }
}
