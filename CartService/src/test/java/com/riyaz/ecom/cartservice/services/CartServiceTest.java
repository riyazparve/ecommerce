package com.riyaz.ecom.cartservice.services;

import com.riyaz.ecom.cartservice.clients.ProductCatalogClient;
import com.riyaz.ecom.cartservice.dtos.CartResponse;
import com.riyaz.ecom.cartservice.dtos.ProductDetails;
import com.riyaz.ecom.cartservice.models.CartItem;
import com.riyaz.ecom.cartservice.repositories.CartItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    @Mock
    private CartItemRepository repository;
    @Mock
    private ProductCatalogClient productCatalogClient;

    private CartService cartService;

    @BeforeEach
    void setUp() {
        cartService = new CartService(repository, productCatalogClient);
    }

    @Test
    void addItemUsesCatalogPriceAndReturnsQuantityAndTotals() {
        CartItem saved = new CartItem(4L, 12L, "Headphones", new BigDecimal("19.99"), null, 2);
        when(productCatalogClient.getProduct(12L)).thenReturn(new ProductDetails("Headphones", 19.99, "/headphones.png"));
        when(repository.findByUserIdAndProductId(4L, 12L)).thenReturn(Optional.empty());
        when(repository.save(any(CartItem.class))).thenReturn(saved);
        when(repository.findAllByUserIdOrderById(4L)).thenReturn(List.of(saved));

        CartResponse response = cartService.addItem(4L, 12L, 2);

        assertEquals(new BigDecimal("39.98"), response.total());
        assertEquals(2, response.items().get(0).quantity());
        assertEquals(new BigDecimal("19.99"), response.items().get(0).unitPrice());
        verify(repository).save(any(CartItem.class));
    }

    @Test
    void addItemRejectsNonPositiveQuantities() {
        assertThrows(ResponseStatusException.class, () -> cartService.addItem(4L, 12L, 0));
        verifyNoInteractions(productCatalogClient);
    }

    @Test
    void addItemRejectsInvalidCatalogPrice() {
        when(productCatalogClient.getProduct(12L)).thenReturn(new ProductDetails("Headphones", -1.0, null));

        assertThrows(ResponseStatusException.class, () -> cartService.addItem(4L, 12L, 1));
        verify(repository, never()).save(any());
    }
}
