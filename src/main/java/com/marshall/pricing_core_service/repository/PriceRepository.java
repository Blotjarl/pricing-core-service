package com.marshall.pricing_core_service.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.marshall.pricing_core_service.domain.Price;

public interface PriceRepository extends JpaRepository<Price, UUID> {

    @Query(
        "SELECT DISTINCT p FROM Price p "
        + "WHERE (:productId IS NULL OR p.productId = :productId) "
        + "AND (:storeId IS NULL OR p.storeId = :storeId) "
        + "AND (:now >= p.effectiveFrom AND :now < p.effectiveTo) "
        + "ORDER BY p.effectiveTo")
    List<Price> findCurrentPriceBySkuAndOrStoreNumber(
        @Param("productId") UUID productId, 
        @Param("storeId") UUID storeId, 
        @Param("now") Instant now
    );

    @Query(
        "SELECT DISTINCT p FROM Price p "
        + "WHERE (:productId IS NULL OR p.productId = :productId) "
        + "AND (:storeId IS NULL OR p.storeId = :storeId) "
        + "ORDER BY p.effectiveTo")
    List<Price> findPriceHistoryBySkuAndOrStoreNumber(
        @Param("productId") UUID productId, 
        @Param("storeId") UUID storeId
    );

    @Query(
        "SELECT DISTINCT p FROM Price p "
        + "WHERE (:productId IS NULL OR p.productId = :productId) "
        + "AND (:storeId IS NULL OR p.storeId = :storeId) "
        + "AND (:time >= p.effectiveFrom AND :time < p.effectiveTo) "
        + "ORDER BY p.effectiveTo")
    List<Price> findPriceAtPointInTimeBySkuAndOrStoreNumber(
        @Param("productId") UUID productId, 
        @Param("storeId") UUID storeId,
        @Param("time") Instant time
    );

    @Query(
        "SELECT DISTINCT p FROM Price p "
        + "WHERE (p.productId = :productId) "
        + "AND (p.storeId = :storeId) "
        + "AND (:time >= p.effectiveFrom AND :time < p.effectiveTo) "
    )
    Optional<Price> findPriceBySkuAndStoreNumberAndTime(
        @Param("productId") UUID productId, 
        @Param("storeId") UUID storeId,
        @Param("time") Instant time
    );

    @Modifying
    @Query("DELETE FROM Price p WHERE p.id = :id")
    int deleteNonPastPriceById(
        @Param("id") UUID id
    );

    @Query("SELECT p FROM Price p WHERE p.id = :id")
    Optional<Price> findPriceById(
        @Param("id") UUID id
    );

    @Modifying(clearAutomatically = true)
    @Query(
        "UPDATE Price p "
        + "SET p.effectiveFrom = COALESCE(:newEffectiveFrom, p.effectiveFrom), "
        + "p.effectiveTo = COALESCE(:newEffectiveTo, p.effectiveTo) "
        + "WHERE p.id = :id")
    int changePriceIntervalById(
        @Param("id") UUID id, 
        @Param("newEffectiveFrom") Instant newEffectiveFrom,
        @Param("newEffectiveTo") Instant newEffectiveTo
    );
}