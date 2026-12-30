package com.riyaz.ecom.productcatalog.controllers;

import com.riyaz.ecom.productcatalog.mappers.ProductDtoMapper;
import com.riyaz.ecom.productcatalog.models.Category;
import com.riyaz.ecom.productcatalog.repositories.CategoryRepository;
import com.riyaz.ecom.productcatalog.repositories.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryControllerTest {
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductDtoMapper productDtoMapper;

    private CategoryController controller;

    @BeforeEach
    void setUp() {
        controller = new CategoryController(categoryRepository, productRepository, productDtoMapper);
    }

    @Test
    void listsCategories() {
        Category category = new Category();
        category.setId(3L);
        category.setName("Electronics");
        when(categoryRepository.findAll()).thenReturn(List.of(category));

        assertEquals("Electronics", controller.list().get(0).getName());
    }

    @Test
    void rejectsUnknownCategoryWhenBrowsingProducts() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> controller.products(99L, 0, 12));
    }

    @Test
    void returnsPageForKnownCategory() {
        Category category = new Category();
        category.setId(3L);
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category));
        when(productRepository.findByCategoryId(org.mockito.ArgumentMatchers.eq(3L), any()))
                .thenReturn(new PageImpl<>(List.of()));

        assertEquals(0, controller.products(3L, 0, 12).getTotalElements());
    }
}
