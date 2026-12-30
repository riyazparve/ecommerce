package com.riyaz.ecom.ordermanagementservice.clients;

import com.riyaz.ecom.ordermanagementservice.dtos.CartDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

@Component
public class RestCartClient implements CartClient {
    private final RestTemplate restTemplate;
    private final String cartServiceUrl;
    private final String internalServiceKey;

    public RestCartClient(RestTemplate restTemplate,
                          @Value("${cart-service.url}") String cartServiceUrl,
                          @Value("${internal.service.key:aft-internal-key}") String internalServiceKey) {
        this.restTemplate = restTemplate;
        this.cartServiceUrl = cartServiceUrl;
        this.internalServiceKey = internalServiceKey;
    }

    @Override
    public void refreshCart(Long userId) {
        restTemplate.exchange(
                cartServiceUrl + "/carts/{userId}/refresh",
                HttpMethod.POST,
                internalEntity(),
                CartDto.class,
                userId
        );
    }

    @Override
    public CartDto getCart(Long userId) {
        return restTemplate.exchange(
                cartServiceUrl + "/carts/{userId}",
                HttpMethod.GET,
                internalEntity(),
                CartDto.class,
                userId
        ).getBody();
    }

    @Override
    public void clearCart(Long userId) {
        restTemplate.exchange(
                cartServiceUrl + "/carts/{userId}",
                HttpMethod.DELETE,
                internalEntity(),
                Void.class,
                userId
        );
    }

    private HttpEntity<Void> internalEntity() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Service-Key", internalServiceKey);
        return new HttpEntity<>(headers);
    }
}
