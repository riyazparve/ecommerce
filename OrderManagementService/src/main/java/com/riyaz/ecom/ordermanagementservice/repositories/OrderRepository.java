package com.riyaz.ecom.ordermanagementservice.repositories;

import com.riyaz.ecom.ordermanagementservice.models.PurchaseOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<PurchaseOrder, Long> {
    @EntityGraph(attributePaths = "items")
    List<PurchaseOrder> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = "items")
    Optional<PurchaseOrder> findByIdAndUserId(Long id, Long userId);
}
