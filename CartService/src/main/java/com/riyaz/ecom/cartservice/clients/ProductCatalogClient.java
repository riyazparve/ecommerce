package com.riyaz.ecom.cartservice.clients;

import com.riyaz.ecom.cartservice.dtos.ProductDetails;

public interface ProductCatalogClient {
    ProductDetails getProduct(Long productId);
}
