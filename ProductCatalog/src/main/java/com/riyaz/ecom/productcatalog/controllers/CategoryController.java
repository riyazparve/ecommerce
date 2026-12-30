package com.riyaz.ecom.productcatalog.controllers;

import com.riyaz.ecom.productcatalog.dtos.CategoryDto;
import com.riyaz.ecom.productcatalog.dtos.ProductDto;
import com.riyaz.ecom.productcatalog.mappers.ProductDtoMapper;
import com.riyaz.ecom.productcatalog.repositories.CategoryRepository;
import com.riyaz.ecom.productcatalog.repositories.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/categories")
public class CategoryController {
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductDtoMapper productDtoMapper;

    public CategoryController(CategoryRepository categoryRepository,
                              ProductRepository productRepository,
                              ProductDtoMapper productDtoMapper) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.productDtoMapper = productDtoMapper;
    }

    @GetMapping
    public List<CategoryDto> list() {
        return categoryRepository.findAll().stream()
                .map(category -> {
                    CategoryDto dto = new CategoryDto();
                    dto.setId(category.getId());
                    dto.setName(category.getName());
                    dto.setDescription(category.getDescription());
                    return dto;
                }).toList();
    }

    @GetMapping("/{categoryId}/products")
    public Page<ProductDto> products(
            @PathVariable Long categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        if (categoryRepository.findById(categoryId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by("id").ascending());
        return productRepository.findByCategoryId(categoryId, pageable)
                .map(productDtoMapper::toDto);
    }
}
