package com.riyaz.ecom.userauthservice.dtos;

public record SavedAddressDto(
        Long id,
        String label,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean primaryAddress
) {
}
