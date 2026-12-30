package com.riyaz.ecom.userauthservice.controllers;

import com.riyaz.ecom.userauthservice.dtos.SignupRequestDto;
import com.riyaz.ecom.userauthservice.dtos.UserDto;
import com.riyaz.ecom.userauthservice.models.Role;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.models.UserDtoMapper;
import com.riyaz.ecom.userauthservice.services.AuthService;
import com.riyaz.ecom.userauthservice.services.IUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {
    @Mock
    private IUserService userService;
    @Mock
    private UserDtoMapper userDtoMapper;
    @Mock
    private AuthService authService;

    @InjectMocks
    private UserController userController;

    @Test
    void getAllUsersMapsUsersToDtos() {
        User user = new User();
        UserDto dto = new UserDto();
        when(userService.getAllUsers()).thenReturn(List.of(user));
        when(userDtoMapper.toDto(user)).thenReturn(dto);

        ResponseEntity<List<UserDto>> response = userController.getAllUsers();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(dto), response.getBody());
    }

    @Test
    void getUserByIdReturnsMappedUser() {
        User user = new User();
        UserDto dto = new UserDto();
        when(userService.getUserById(7L)).thenReturn(user);
        when(userDtoMapper.toDto(user)).thenReturn(dto);

        ResponseEntity<UserDto> response = userController.getUserById(7L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(dto, response.getBody());
    }

    @Test
    void getUserByIdReturnsNotFoundForMissingUser() {
        when(userService.getUserById(7L)).thenThrow(new IllegalArgumentException("User not found"));

        ResponseEntity<UserDto> response = userController.getUserById(7L);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void createUserUsesSignupFlowToHandlePasswordAndReturnsCreatedDto() {
        SignupRequestDto request = new SignupRequestDto();
        request.setName("New User");
        request.setEmail("new@example.com");
        request.setPhoneNumber("555-0100");
        request.setPassword("plain-password");
        User user = new User();
        UserDto dto = new UserDto();
        when(authService.signup("New User", "new@example.com", "555-0100", "plain-password"))
                .thenReturn(user);
        when(userDtoMapper.toDto(user)).thenReturn(dto);

        ResponseEntity<UserDto> response = userController.createUser(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertSame(dto, response.getBody());
        verify(authService).signup("New User", "new@example.com", "555-0100", "plain-password");
        verify(userService, never()).createUser(any(User.class));
    }

    @Test
    void replaceUserPreservesStoredPasswordAndProtectedFields() {
        Date creationDate = new Date(1_000L);
        User existing = new User();
        existing.setPassword("bcrypt-hash");
        existing.setPhoneNumber("555-0000");
        existing.setCreationDate(creationDate);
        existing.setStatus(com.riyaz.ecom.userauthservice.models.Status.ACTIVE);
        UserDto request = new UserDto();
        UserDto responseDto = new UserDto();
        User replacement = new User();
        when(userService.getUserById(9L)).thenReturn(existing);
        when(userDtoMapper.toEntity(request)).thenReturn(replacement);
        when(userService.replaceUser(9L, replacement)).thenReturn(replacement);
        when(userDtoMapper.toDto(replacement)).thenReturn(responseDto);

        ResponseEntity<UserDto> response = userController.replaceUser(9L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(responseDto, response.getBody());
        assertEquals(9L, replacement.getId());
        assertEquals("bcrypt-hash", replacement.getPassword());
        assertEquals("555-0000", replacement.getPhoneNumber());
        assertEquals(com.riyaz.ecom.userauthservice.models.Status.ACTIVE, replacement.getStatus());
        assertNotNull(replacement.getModificationDate());
        verify(userService).replaceUser(9L, replacement);
    }

    @Test
    void patchUserChangesOnlySuppliedProfileFieldsAndPreservesPassword() {
        User existing = new User();
        existing.setPassword("bcrypt-hash");
        existing.setName("Old Name");
        existing.setEmail("old@example.com");
        UserDto request = new UserDto();
        request.setName("New Name");
        UserDto responseDto = new UserDto();
        when(userService.getUserById(9L)).thenReturn(existing);
        when(userService.updateUser(9L, existing)).thenReturn(existing);
        when(userDtoMapper.toDto(existing)).thenReturn(responseDto);

        ResponseEntity<UserDto> response = userController.updateUser(9L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("New Name", existing.getName());
        assertEquals("old@example.com", existing.getEmail());
        assertEquals("bcrypt-hash", existing.getPassword());
        verify(userDtoMapper, never()).toEntity(request);
        verify(userService).updateUser(9L, existing);
    }

    @Test
    void patchUserMapsProvidedRoles() {
        User existing = new User();
        UserDto request = new UserDto();
        Role role = new Role();
        request.setRole(List.of());
        User mapped = new User();
        mapped.setRole(List.of(role));
        when(userService.getUserById(9L)).thenReturn(existing);
        when(userDtoMapper.toEntity(request)).thenReturn(mapped);
        when(userService.updateUser(9L, existing)).thenReturn(existing);
        when(userDtoMapper.toDto(existing)).thenReturn(new UserDto());

        userController.updateUser(9L, request);

        assertEquals(List.of(role), existing.getRole());
        verify(userDtoMapper).toEntity(request);
    }

    @Test
    void deleteUserReturnsNoContent() {
        ResponseEntity<Void> response = userController.deleteUser(9L);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(userService).deleteUser(9L);
    }
}
