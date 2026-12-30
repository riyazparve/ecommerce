package com.riyaz.ecom.ordermanagementservice.dtos;

public record DeliveryAddress(
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode,
        String country
) {
}
