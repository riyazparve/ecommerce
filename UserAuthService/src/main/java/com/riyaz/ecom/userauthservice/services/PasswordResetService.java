package com.riyaz.ecom.userauthservice.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.riyaz.ecom.userauthservice.dtos.EmailDto;
import com.riyaz.ecom.userauthservice.models.PasswordResetToken;
import com.riyaz.ecom.userauthservice.models.Status;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.models.UserSession;
import com.riyaz.ecom.userauthservice.repositories.PasswordResetTokenRepository;
import com.riyaz.ecom.userauthservice.repositories.UserRepository;
import com.riyaz.ecom.userauthservice.repositories.UserSessionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

@Service
public class PasswordResetService {
    private static final String PASSWORD_RESET_TOPIC = "password-reset";
    private static final long TOKEN_LIFETIME_SECONDS = 15 * 60;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String resetUrl;

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository passwordResetTokenRepository,
                                UserSessionRepository userSessionRepository,
                                PasswordEncoder passwordEncoder,
                                KafkaTemplate<String, String> kafkaTemplate,
                                ObjectMapper objectMapper,
                                @Value("${app.password-reset-url:http://localhost:3000/reset-password}") String resetUrl) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.userSessionRepository = userSessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.resetUrl = resetUrl;
    }

    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }

        userRepository.findByEmail(email).ifPresent(user -> {
            passwordResetTokenRepository.deleteAllByUser(user);
            String rawToken = generateToken();

            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(hashToken(rawToken));
            resetToken.setExpiresAt(Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS));
            passwordResetTokenRepository.save(resetToken);

            EmailDto emailDto = new EmailDto();
            emailDto.setTo(user.getEmail());
            emailDto.setSubject("Reset your password");
            emailDto.setBody("Use this link within 15 minutes to reset your password: "
                    + resetUrl + "?token=" + rawToken);
            emailDto.setTopic(PASSWORD_RESET_TOPIC);

            try {
                String message = objectMapper.writeValueAsString(emailDto);
                CompletableFuture.runAsync(() -> {
                    try {
                        kafkaTemplate.send(PASSWORD_RESET_TOPIC, message);
                    } catch (Exception exception) {
                        // Reset state is already valid; notification delivery is best-effort.
                    }
                });
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Could not create password reset email", e);
            }
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank() || newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("A valid token and non-empty password are required");
        }

        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHashForUpdate(hashToken(rawToken))
                .filter(token -> token.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset token"));

        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setModificationDate(java.util.Date.from(Instant.now()));
        userRepository.save(user);

        for (UserSession session : userSessionRepository.findAllByUserAndStatus(user, Status.ACTIVE)) {
            session.setStatus(Status.INACTIVE);
            userSessionRepository.save(session);
        }
        passwordResetTokenRepository.delete(resetToken);
    }

    private String generateToken() {
        byte[] tokenBytes = new byte[32];
        SECURE_RANDOM.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private String hashToken(String rawToken) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
