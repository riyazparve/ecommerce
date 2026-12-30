package com.riyaz.ecom.ordermanagementservice.clients;

import com.riyaz.ecom.ordermanagementservice.dtos.CartDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class RestCartClient implements CartClient {
    private final RestTemplate restTemplate;
    private final String cartServiceUrl;

    public RestCartClient(RestTemplate restTemplate, @Value("${cart-service.url}") String cartServiceUrl) {
        this.restTemplate = restTemplate;
        this.cartServiceUrl = cartServiceUrl;
    }

    @Override
    public void refreshCart(Long userId) {
        restTemplate.postForObject(cartServiceUrl + "/carts/{userId}/refresh", null, CartDto.class, userId);
    }

    @Override
    public CartDto getCart(Long userId) {
        return restTemplate.getForObject(cartServiceUrl + "/carts/{userId}", CartDto.class, userId);
    }

    @Override
    public void clearCart(Long userId) {
        restTemplate.delete(cartServiceUrl + "/carts/{userId}", userId);
    }
}
