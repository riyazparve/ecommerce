package com.riyaz.ecom.userauthservice.controllers;

import com.riyaz.ecom.userauthservice.dtos.SavedAddressDto;
import com.riyaz.ecom.userauthservice.models.SavedAddress;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.repositories.SavedAddressRepository;
import com.riyaz.ecom.userauthservice.services.IUserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/users/{userId}/addresses")
public class SavedAddressController {
    private final IUserService userService;
    private final SavedAddressRepository repository;

    public SavedAddressController(IUserService userService, SavedAddressRepository repository) {
        this.userService = userService;
        this.repository = repository;
    }

    @GetMapping
    public List<SavedAddressDto> list(@PathVariable Long userId) {
        return repository.findAllByUserIdOrderByPrimaryAddressDescIdAsc(userId)
                .stream().map(this::toDto).toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<SavedAddressDto> create(@PathVariable Long userId,
                                                   @RequestBody SavedAddressDto request) {
        validateRequest(request);
        User user = userService.getUserById(userId);
        if (request.primaryAddress()) {
            repository.findAllByUserIdOrderByPrimaryAddressDescIdAsc(userId)
                    .forEach(address -> address.setPrimaryAddress(false));
        }
        SavedAddress address = toEntity(request, user);
        address.setPrimaryAddress(request.primaryAddress());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(repository.save(address)));
    }

    @PutMapping("/{addressId}")
    @Transactional
    public SavedAddressDto replace(@PathVariable Long userId,
                                   @PathVariable Long addressId,
                                   @RequestBody SavedAddressDto request) {
        validateRequest(request);
        SavedAddress existing = repository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Address not found"));
        if (request.primaryAddress()) {
            repository.findAllByUserIdOrderByPrimaryAddressDescIdAsc(userId)
                    .forEach(address -> address.setPrimaryAddress(false));
            existing.setPrimaryAddress(true);
        } else {
            existing.setPrimaryAddress(false);
        }
        existing.setLabel(request.label().trim());
        existing.setAddressLine1(request.addressLine1().trim());
        existing.setAddressLine2(blankToNull(request.addressLine2()));
        existing.setCity(request.city().trim());
        existing.setState(request.state().trim());
        existing.setPostalCode(request.postalCode().trim());
        existing.setCountry(request.country().trim());
        return toDto(repository.save(existing));
    }

    @DeleteMapping("/{addressId}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long userId, @PathVariable Long addressId) {
        SavedAddress existing = repository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Address not found"));
        repository.delete(existing);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{addressId}/primary")
    @Transactional
    public SavedAddressDto setPrimary(@PathVariable Long userId, @PathVariable Long addressId) {
        SavedAddress existing = repository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Address not found"));
        repository.findAllByUserIdOrderByPrimaryAddressDescIdAsc(userId)
                .forEach(address -> address.setPrimaryAddress(false));
        existing.setPrimaryAddress(true);
        return toDto(repository.save(existing));
    }

    private SavedAddress toEntity(SavedAddressDto dto, User user) {
        SavedAddress address = new SavedAddress();
        address.setUser(user);
        address.setLabel(dto.label().trim());
        address.setAddressLine1(dto.addressLine1().trim());
        address.setAddressLine2(blankToNull(dto.addressLine2()));
        address.setCity(dto.city().trim());
        address.setState(dto.state().trim());
        address.setPostalCode(dto.postalCode().trim());
        address.setCountry(dto.country().trim());
        return address;
    }

    private SavedAddressDto toDto(SavedAddress address) {
        return new SavedAddressDto(
                address.getId(), address.getLabel(), address.getAddressLine1(),
                address.getAddressLine2(), address.getCity(), address.getState(),
                address.getPostalCode(), address.getCountry(), address.isPrimaryAddress()
        );
    }

    private void validateRequest(SavedAddressDto request) {
        if (request == null || isBlank(request.label()) || isBlank(request.addressLine1())
                || isBlank(request.city()) || isBlank(request.state())
                || isBlank(request.postalCode()) || isBlank(request.country())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Complete address details are required");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }
}
