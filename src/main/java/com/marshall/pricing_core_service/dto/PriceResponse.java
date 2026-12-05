package com.marshall.pricing_core_service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.marshall.pricing_core_service.domain.Actor;
import com.marshall.pricing_core_service.domain.Price;

public record PriceResponse (
    UUID priceId,
    UUID productId,
    UUID storeId,
    BigDecimal price,
    BigDecimal costAtSubmission,
    Actor actor,
    Instant effectiveFrom,
    Instant effectiveTo
)
{
    public static PriceResponse from(Price price) {
        return new PriceResponse(
            price.getId(),
            price.getProductId(),
            price.getStoreId(),
            price.getPrice(),
            price.getCostAtSubmission(),
            price.getActor(),
            price.getEffectiveFrom(),
            price.getEffectiveTo()
        );
    }
}
