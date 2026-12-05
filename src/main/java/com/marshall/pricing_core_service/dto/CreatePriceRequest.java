package com.marshall.pricing_core_service.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import com.marshall.pricing_core_service.domain.Actor;

public record CreatePriceRequest (
    @NotNull String sku,
    @NotNull String storeNumber,
    @NotNull @Positive BigDecimal price,
    @NotNull Actor actor,
    @NotNull Instant effectiveFrom,
    @NotNull Instant effectiveTo) {
}
