package com.riyaz.ecom.userauthservice.services;

import com.riyaz.ecom.userauthservice.models.Role;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.repositories.PasswordResetTokenRepository;
import com.riyaz.ecom.userauthservice.repositories.UserRepository;
import com.riyaz.ecom.userauthservice.repositories.UserSessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private UserSessionRepository userSessionRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void getAllUsersReturnsRepositoryResults() {
        List<User> users = List.of(new User(), new User());
        when(userRepository.findAll()).thenReturn(users);

        assertSame(users, userService.getAllUsers());
    }

    @Test
    void getUserByIdReturnsExistingUser() {
        User user = new User();
        when(userRepository.findById(4L)).thenReturn(Optional.of(user));

        assertSame(user, userService.getUserById(4L));
    }

    @Test
    void getUserByIdThrowsForMissingUser() {
        when(userRepository.findById(4L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> userService.getUserById(4L));
    }

    @Test
    void createUserPersistsUser() {
        User user = new User();
        when(userRepository.save(user)).thenReturn(user);

        assertSame(user, userService.createUser(user));
        verify(userRepository).save(user);
    }

    @Test
    void updateUserChangesOnlyProvidedFieldsAndPreservesCredentials() {
        User existing = new User();
        existing.setName("Old Name");
        existing.setEmail("old@example.com");
        existing.setPassword("bcrypt-hash");
        existing.setPhoneNumber("555-0000");
        User update = new User();
        update.setName("New Name");
        when(userRepository.findById(4L)).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);

        User result = userService.updateUser(4L, update);

        assertSame(existing, result);
        assertEquals("New Name", existing.getName());
        assertEquals("old@example.com", existing.getEmail());
        assertEquals("bcrypt-hash", existing.getPassword());
        assertEquals("555-0000", existing.getPhoneNumber());
        verify(userRepository).save(existing);
    }

    @Test
    void updateUserUpdatesEmailAndRolesWhenProvided() {
        User existing = new User();
        User update = new User();
        update.setEmail("new@example.com");
        List<Role> roles = List.of(new Role());
        update.setRole(roles);
        when(userRepository.findById(4L)).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);

        userService.updateUser(4L, update);

        assertEquals("new@example.com", existing.getEmail());
        assertSame(roles, existing.getRole());
    }

    @Test
    void replaceUserReplacesProfileButPreservesPasswordAndOtherStoredFields() {
        User existing = new User();
        existing.setName("Old Name");
        existing.setEmail("old@example.com");
        existing.setPassword("bcrypt-hash");
        existing.setPhoneNumber("555-0000");
        User replacement = new User();
        replacement.setName("New Name");
        replacement.setEmail("new@example.com");
        replacement.setRole(List.of(new Role()));
        when(userRepository.findById(4L)).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);

        User result = userService.replaceUser(4L, replacement);

        assertSame(existing, result);
        assertEquals("New Name", existing.getName());
        assertEquals("new@example.com", existing.getEmail());
        assertEquals("bcrypt-hash", existing.getPassword());
        assertEquals("555-0000", existing.getPhoneNumber());
        assertSame(replacement.getRole(), existing.getRole());
    }

    @Test
    void deleteUserRemovesSessionsAndResetTokensBeforeDeletingUser() {
        User user = new User();
        when(userRepository.findById(4L)).thenReturn(Optional.of(user));

        userService.deleteUser(4L);

        verify(passwordResetTokenRepository).deleteAllByUser(user);
        verify(userSessionRepository).deleteAllByUser(user);
        verify(userRepository).delete(user);
    }

    @Test
    void deleteUserRejectsNullId() {
        assertThrows(IllegalArgumentException.class, () -> userService.deleteUser(null));

        verify(userRepository, never()).findById(any());
    }
}
