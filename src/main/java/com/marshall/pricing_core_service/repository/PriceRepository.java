package com.marshall.pricing_core_service.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.marshall.pricing_core_service.domain.Price;

public interface PriceRepository extends JpaRepository<Price, UUID> {

}