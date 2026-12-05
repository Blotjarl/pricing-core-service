package com.marshall.pricing_core_service.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.marshall.pricing_core_service.domain.Store;

public interface StoreRepository extends JpaRepository<Store, UUID> {

    Optional<Store> findByStoreNumber(String StoreNumber);

    @Query("SELECT s.id FROM Store s WHERE s.storeNumber = :storeNumber")
    Optional<UUID> findIdByStoreNumber(@Param("storeNumber") String StoreNumber);
}