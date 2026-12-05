package com.marshall.pricing_core_service.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.marshall.pricing_core_service.dto.PriceResponse;
import com.marshall.pricing_core_service.dto.CreatePriceRequest;
import com.marshall.pricing_core_service.service.PriceService;
import com.marshall.pricing_core_service.domain.Price;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/prices")
public class PriceController {
    private final PriceService priceService;

    public PriceController(PriceService priceService){
        this.priceService = priceService;
    }

    @PostMapping
    public ResponseEntity<PriceResponse> createPrice(@Valid @RequestBody CreatePriceRequest request) {
        Price price = priceService.createPrice(
            request.sku(), 
            request.storeNumber(), 
            request.price(), 
            request.actor(), 
            request.effectiveFrom(), 
            request.effectiveTo());
        return ResponseEntity.status(HttpStatus.CREATED).body(PriceResponse.from(price));
    }

    //GetCurrentPriceByStoreAndOrProduct

    //GetPriceHistoryByStoreAndOrProduct

    //GetPricesByTimeWindow

    //ChangePriceEntryByID

    //SearchProductsByStore

    //SearchStoresByProduct

    //ChangeProductCost
}
