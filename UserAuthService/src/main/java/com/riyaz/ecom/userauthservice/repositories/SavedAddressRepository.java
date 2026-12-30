package com.riyaz.ecom.userauthservice.repositories;

import com.riyaz.ecom.userauthservice.models.SavedAddress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavedAddressRepository extends JpaRepository<SavedAddress, Long> {
    List<SavedAddress> findAllByUserIdOrderByPrimaryAddressDescIdAsc(Long userId);
    Optional<SavedAddress> findByIdAndUserId(Long id, Long userId);
    void deleteAllByUserId(Long userId);
}
