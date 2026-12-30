package com.riyaz.ecom.userauthservice.controllers;

import com.riyaz.ecom.userauthservice.dtos.SavedAddressDto;
import com.riyaz.ecom.userauthservice.models.SavedAddress;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.repositories.SavedAddressRepository;
import com.riyaz.ecom.userauthservice.services.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavedAddressControllerTest {
    @Mock
    private IUserService userService;
    @Mock
    private SavedAddressRepository repository;

    private SavedAddressController controller;

    @BeforeEach
    void setUp() {
        controller = new SavedAddressController(userService, repository);
    }

    @Test
    void createsPrimaryAddressAndClearsExistingPrimaryFlags() {
        User user = new User();
        user.setId(7L);
        SavedAddress existing = new SavedAddress();
        existing.setPrimaryAddress(true);
        when(userService.getUserById(7L)).thenReturn(user);
        when(repository.findAllByUserIdOrderByPrimaryAddressDescIdAsc(7L)).thenReturn(List.of(existing));
        when(repository.save(any(SavedAddress.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SavedAddressDto result = controller.create(7L, validAddress()).getBody();

        assertEquals(true, result.primaryAddress());
        assertEquals(false, existing.isPrimaryAddress());
    }

    @Test
    void rejectsIncompleteAddress() {
        SavedAddressDto incomplete = new SavedAddressDto(
                null, "", "", null, "", "", "", "", false);

        assertThrows(ResponseStatusException.class, () -> controller.create(7L, incomplete));
    }

    private SavedAddressDto validAddress() {
        return new SavedAddressDto(
                null, "Home", "1 Main Street", null,
                "Springfield", "IL", "62701", "US", true
        );
    }
}
