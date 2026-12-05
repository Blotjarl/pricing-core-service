package com.marshall.pricing_core_service.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.marshall.pricing_core_service.domain.Store;

public interface StoreRepository extends JpaRepository<Store, UUID> {

    Optional<Store> findByStoreNumber(String StoreNumber);
    Optional<UUID> findIdByStoreNumber(String StoreNumber);
}