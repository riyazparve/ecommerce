package com.riyaz.ecom.productcatalog.controllers;

import com.riyaz.ecom.productcatalog.dtos.ProductDto;
import com.riyaz.ecom.productcatalog.dtos.UserDto;
import com.riyaz.ecom.productcatalog.exceptions.ProductNotFoundException;
import com.riyaz.ecom.productcatalog.mappers.ProductDtoMapper;
import com.riyaz.ecom.productcatalog.models.Product;
import com.riyaz.ecom.productcatalog.services.IProductService;
import com.riyaz.ecom.productcatalog.validators.ProductValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/products")
@Slf4j
public class ProductController {
    private final IProductService productService;
    private final ProductValidator productValidator;
    private final ProductDtoMapper productDtoMapper;
    private final RestTemplate restTemplate;

    public ProductController(IProductService productService, ProductValidator productValidator, ProductDtoMapper productDtoMapper, RestTemplate restTemplate) {
        this.productService = productService;
        this.productValidator = productValidator;
        this.productDtoMapper = productDtoMapper;
        this.restTemplate = restTemplate;
    }

    // This API needs pagination reading all product at once is not a good design practise
    @GetMapping
    public ResponseEntity<List<ProductDto>> getAllProducts() {
        List<Product> products = productService.getAllProducts();
        return ResponseEntity.ok(products.stream().map(productDtoMapper::toDto).toList());
    }

    // 2.2. Product Details: Detailed product pages with product images, descriptions, specifications, and other relevant information.
    @GetMapping("/{productId}")
    public ResponseEntity<ProductDto> getProductById(@PathVariable("productId") Long id) {
        productValidator.validateProductId(id);
        Product product = productService.getProductById(id);
        if (product == null) {
            throw new ProductNotFoundException(id);
        }
        return ResponseEntity.ok(productDtoMapper.toDto(product));
    }

    @PostMapping
    public ResponseEntity<ProductDto> createProduct(@RequestBody ProductDto productDto) {
        Product request = productDtoMapper.toEntity(productDto);
        Product response = productService.createProduct(request);
        return ResponseEntity.ok(productDtoMapper.toDto(response));
    }


    @PostMapping("/all")
    public ResponseEntity<List<ProductDto>> createProduct(@RequestBody List<ProductDto> productDtoList) {
        List<ProductDto> responseList = new ArrayList<>();
        for (ProductDto productDto : productDtoList) {
            Product request = productDtoMapper.toEntity(productDto);
            Product response = productService.createProduct(request);
            responseList.add(productDtoMapper.toDto(response));
        }
        return ResponseEntity.ok(responseList);
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ProductDto> replaceProduct(@PathVariable("productId") Long id, @RequestBody ProductDto productDto) {
        Product request = productDtoMapper.toEntity(productDto);
        Product response = productService.replaceProduct(id, request);
        return ResponseEntity.ok(productDtoMapper.toDto(response));
    }

    @PatchMapping("/{productId}")
    public ResponseEntity<ProductDto> updateProduct(@PathVariable("productId") Long id, @RequestBody ProductDto productDto) {
        Product request = productDtoMapper.toEntity(productDto);
        Product response = productService.updateProduct(id, request);
        return ResponseEntity.ok(productDtoMapper.toDto(response));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<ProductDto> deleteProduct(@PathVariable("productId") Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }


    @GetMapping("{productId}/{userId}")
    public ResponseEntity<ProductDto> getUserByProductIdAndUserId(@PathVariable Long productId, @PathVariable Long userId) {
        Product product = null;
        try {
            product = productService.getProductById(productId);
            UserDto userDto = restTemplate.getForEntity("http://UserAuthService/users/{userId}", UserDto.class, userId).getBody();
            log.info("UserDto: {}", userDto);
        } catch (Exception e) {
            log.error("Error occurred while fetching user: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
        ProductDto productDto = productDtoMapper.toDto(product);
        return ResponseEntity.ok(productDto);
    }

}
