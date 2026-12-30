package com.riyaz.ecom.userauthservice.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.riyaz.ecom.userauthservice.dtos.EmailDto;
import com.riyaz.ecom.userauthservice.models.PasswordResetToken;
import com.riyaz.ecom.userauthservice.models.Status;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.models.UserSession;
import com.riyaz.ecom.userauthservice.repositories.PasswordResetTokenRepository;
import com.riyaz.ecom.userauthservice.repositories.UserRepository;
import com.riyaz.ecom.userauthservice.repositories.UserSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private UserSessionRepository userSessionRepository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private PasswordResetService passwordResetService;

    @BeforeEach
    void setUp() {
        passwordResetService = new PasswordResetService(userRepository, passwordResetTokenRepository,
                userSessionRepository, passwordEncoder, kafkaTemplate, objectMapper,
                "https://shop.example/reset-password");
    }

    @Test
    void requestForUnknownEmailDoesNotRevealWhetherAccountExists() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> passwordResetService.requestPasswordReset("unknown@example.com"));

        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
        verify(kafkaTemplate, never()).send(anyString(), anyString());
    }

    @Test
    void requestForBlankEmailDoesNotQueryOrCreateResetTokens() {
        passwordResetService.requestPasswordReset(" ");

        verifyNoInteractions(userRepository, passwordResetTokenRepository, kafkaTemplate);
    }

    @Test
    void requestStoresOnlyTokenHashAndEmailsExpiringLink() throws Exception {
        User user = new User();
        user.setEmail("user@example.com");
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        passwordResetService.requestPasswordReset(user.getEmail());

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(tokenCaptor.capture());
        PasswordResetToken storedToken = tokenCaptor.getValue();
        assertSame(user, storedToken.getUser());
        assertEquals(64, storedToken.getTokenHash().length());
        assertTrue(storedToken.getExpiresAt().isAfter(Instant.now()));

        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("password-reset"), messageCaptor.capture());
        EmailDto email = objectMapper.readValue(messageCaptor.getValue(), EmailDto.class);
        assertEquals(user.getEmail(), email.getTo());
        assertTrue(email.getBody().contains("https://shop.example/reset-password?token="));
        String rawToken = email.getBody().substring(email.getBody().lastIndexOf('=') + 1);
        assertNotEquals(rawToken, storedToken.getTokenHash());
        assertTrue(storedToken.getTokenHash().matches("[0-9a-f]{64}"));
    }

    @Test
    void newResetRequestInvalidatesExistingResetTokens() {
        User user = new User();
        user.setEmail("user@example.com");
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        passwordResetService.requestPasswordReset(user.getEmail());

        verify(passwordResetTokenRepository).deleteAllByUser(user);
        verify(passwordResetTokenRepository).save(any(PasswordResetToken.class));
    }

    @Test
    void resetChangesHashedPasswordInvalidatesSessionsAndConsumesToken() {
        String rawToken = "single-use-token";
        User user = new User();
        user.setPassword(passwordEncoder.encode("old-password"));
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setExpiresAt(Instant.now().plusSeconds(60));
        UserSession session = new UserSession();
        session.setStatus(Status.ACTIVE);
        when(passwordResetTokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.of(resetToken));
        when(userSessionRepository.findAllByUserAndStatus(user, Status.ACTIVE)).thenReturn(List.of(session));

        passwordResetService.resetPassword(rawToken, "new-password");

        assertTrue(passwordEncoder.matches("new-password", user.getPassword()));
        assertFalse(passwordEncoder.matches("old-password", user.getPassword()));
        assertEquals(Status.INACTIVE, session.getStatus());
        verify(userRepository).save(user);
        verify(userSessionRepository).save(session);
        verify(passwordResetTokenRepository).delete(resetToken);
    }

    @Test
    void resetRejectsExpiredToken() {
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setExpiresAt(Instant.now().minusSeconds(1));
        when(passwordResetTokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.of(resetToken));

        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.resetPassword("expired-token", "new-password"));

        verify(userRepository, never()).save(any(User.class));
        verify(passwordResetTokenRepository, never()).delete(any(PasswordResetToken.class));
    }

    @Test
    void resetRejectsUnknownToken() {
        when(passwordResetTokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.resetPassword("unknown-token", "new-password"));

        verify(userRepository, never()).save(any(User.class));
        verify(passwordResetTokenRepository, never()).delete(any(PasswordResetToken.class));
    }

    @Test
    void resetRejectsEmptyPassword() {
        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.resetPassword("token", " "));

        verify(passwordResetTokenRepository, never()).findByTokenHashForUpdate(anyString());
    }
}
