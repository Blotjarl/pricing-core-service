package com.marshall.pricing_core_service.repository;

import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;



import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.marshall.pricing_core_service.domain.Product;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findBySku(String sku);

    @Query("SELECT p.id FROM Product p WHERE p.sku = :sku")
    Optional<UUID> findIdBySku(@Param("sku") String sku);

    @Query("SELECT p.cost FROM Product p WHERE p.sku = :sku")
    Optional<BigDecimal> findCostBySku(@Param("sku") String sku);

}