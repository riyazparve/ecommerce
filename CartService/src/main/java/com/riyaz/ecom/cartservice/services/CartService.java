package com.riyaz.ecom.cartservice.services;

import com.riyaz.ecom.cartservice.clients.ProductCatalogClient;
import com.riyaz.ecom.cartservice.dtos.CartItemResponse;
import com.riyaz.ecom.cartservice.dtos.CartResponse;
import com.riyaz.ecom.cartservice.dtos.ProductDetails;
import com.riyaz.ecom.cartservice.models.CartItem;
import com.riyaz.ecom.cartservice.repositories.CartItemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class CartService {
    private final CartItemRepository cartItemRepository;
    private final ProductCatalogClient productCatalogClient;

    public CartService(CartItemRepository cartItemRepository, ProductCatalogClient productCatalogClient) {
        this.cartItemRepository = cartItemRepository;
        this.productCatalogClient = productCatalogClient;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {
        validateUserId(userId);
        return toResponse(userId, cartItemRepository.findAllByUserIdOrderById(userId));
    }

    @Transactional
    public CartResponse refreshCart(Long userId) {
        validateUserId(userId);
        List<CartItem> items = cartItemRepository.findAllByUserIdOrderById(userId);
        for (CartItem item : items) {
            ProductDetails product = productCatalogClient.getProduct(item.getProductId());
            if (product == null || product.name() == null || product.name().isBlank()
                    || product.price() == null || !Double.isFinite(product.price()) || product.price() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Product catalog returned invalid product details");
            }
            item.setProductName(product.name());
            item.setUnitPrice(BigDecimal.valueOf(product.price()).setScale(2, RoundingMode.HALF_UP));
            item.setImageUrl(product.imageUrl());
        }
        cartItemRepository.saveAll(items);
        return toResponse(userId, items);
    }

    @Transactional
    public CartResponse addItem(Long userId, Long productId, Integer quantity) {
        validateUserId(userId);
        validateProductId(productId);
        validateQuantity(quantity);

        ProductDetails product = productCatalogClient.getProduct(productId);
        if (product == null || product.name() == null || product.name().isBlank()
                || product.price() == null || !Double.isFinite(product.price()) || product.price() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Product catalog returned invalid product details");
        }

        BigDecimal price = BigDecimal.valueOf(product.price()).setScale(2, RoundingMode.HALF_UP);
        CartItem item = cartItemRepository.findByUserIdAndProductId(userId, productId)
                .orElseGet(() -> new CartItem(userId, productId, product.name(), price, product.imageUrl(), 0));
        if (item.getQuantity() > Integer.MAX_VALUE - quantity) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Requested quantity is too large");
        }
        item.setProductName(product.name());
        item.setUnitPrice(price);
        item.setImageUrl(product.imageUrl());
        item.setQuantity(item.getQuantity() + quantity);
        cartItemRepository.save(item);
        return getCart(userId);
    }

    @Transactional
    public CartResponse setQuantity(Long userId, Long productId, Integer quantity) {
        validateUserId(userId);
        validateProductId(productId);
        validateQuantity(quantity);
        CartItem item = cartItemRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
        item.setQuantity(quantity);
        cartItemRepository.save(item);
        return getCart(userId);
    }

    @Transactional
    public void removeItem(Long userId, Long productId) {
        validateUserId(userId);
        validateProductId(productId);
        if (cartItemRepository.findByUserIdAndProductId(userId, productId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found");
        }
        cartItemRepository.deleteByUserIdAndProductId(userId, productId);
    }

    @Transactional
    public void clearCart(Long userId) {
        validateUserId(userId);
        cartItemRepository.deleteAllByUserId(userId);
    }

    private CartResponse toResponse(Long userId, List<CartItem> items) {
        List<CartItemResponse> itemResponses = items.stream()
                .map(item -> new CartItemResponse(
                        item.getProductId(),
                        item.getProductName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP),
                        item.getImageUrl()))
                .toList();
        BigDecimal total = itemResponses.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new CartResponse(userId, itemResponses, total);
    }

    private void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User ID must be positive");
        }
    }

    private void validateProductId(Long productId) {
        if (productId == null || productId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID must be positive");
        }
    }

    private void validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
        }
    }
}
