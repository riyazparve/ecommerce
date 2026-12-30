package com.riyaz.ecom.productcatalog.repositories;

import com.riyaz.ecom.productcatalog.models.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    Page<Product> findByNameContainingIgnoreCase(String query, Pageable pageable);
    Page<Product> findByName(String query, Pageable pageable);
    Page<Product> findByCategoryId(Long categoryId, Pageable pageable);
}
