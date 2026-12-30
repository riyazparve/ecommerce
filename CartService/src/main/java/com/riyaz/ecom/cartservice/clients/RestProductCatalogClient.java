package com.riyaz.ecom.cartservice.clients;

import com.riyaz.ecom.cartservice.dtos.ProductDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class RestProductCatalogClient implements ProductCatalogClient {
    private final RestTemplate restTemplate;
    private final String productCatalogUrl;

    public RestProductCatalogClient(
            RestTemplate restTemplate,
            @Value("${product-catalog.url}") String productCatalogUrl
    ) {
        this.restTemplate = restTemplate;
        this.productCatalogUrl = productCatalogUrl;
    }

    @Override
    public ProductDetails getProduct(Long productId) {
        return restTemplate.getForObject(productCatalogUrl + "/products/{productId}", ProductDetails.class, productId);
    }
}
