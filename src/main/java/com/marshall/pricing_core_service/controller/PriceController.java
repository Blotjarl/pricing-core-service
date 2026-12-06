package com.marshall.pricing_core_service.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.UUID;

import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.marshall.pricing_core_service.domain.Price;
import com.marshall.pricing_core_service.dto.CreatePriceRequest;
import com.marshall.pricing_core_service.dto.PriceResponse;
import com.marshall.pricing_core_service.service.PriceService;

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

    @GetMapping("/current") 
    public List<PriceResponse> findCurrentPriceBySkuAndOrStoreNumber(
        @RequestParam(required = false) String sku,
        @RequestParam(required = false) String storeNumber) {
        return priceService.findCurrentPriceBySkuAndOrStoreNumber(sku, storeNumber).stream()
                .map(PriceResponse::from)
                .collect(Collectors.toList());
    }
    
    @GetMapping("/history") 
    public List<PriceResponse> findPriceHistoryBySkuAndOrStoreNumber(
        @RequestParam(required = false) String sku,
        @RequestParam(required = false) String storeNumber) {
        return priceService.findPriceHistoryBySkuAndOrStoreNumber(sku, storeNumber).stream()
                .map(PriceResponse::from)
                .collect(Collectors.toList());
    }

    @GetMapping("/time") 
    public List<PriceResponse> findPriceAtPointInTimeBySkuAndOrStoreNumber(
        @RequestParam(required = true) Instant searchTime,
        @RequestParam(required = false) String sku,
        @RequestParam(required = false) String storeNumber) {
        return priceService.findPriceAtPointInTimeBySkuAndOrStoreNumber(searchTime, sku, storeNumber).stream()
                .map(PriceResponse::from)
                .collect(Collectors.toList());
    }

    @PostMapping("/pricechange")
    public ResponseEntity<PriceResponse> changeCurrentPriceBySkuAndStoreNumber(
        @RequestParam(required = true) String sku, 
        @RequestParam(required = true) String storeNumber, 
        @RequestParam(required = true) @Positive BigDecimal price) {
        Price newPrice = priceService.changeCurrentPriceBySkuAndStoreNumber(sku, storeNumber, price);
        return ResponseEntity.status(HttpStatus.OK).body(PriceResponse.from(newPrice));
    }

    @PostMapping("/intervalchange") 
    public ResponseEntity<PriceResponse> changePriceIntervalById(
        UUID priceId,
        @RequestParam(required = false) Instant newEffectiveFrom,
        @RequestParam(required = false) Instant newEffectiveTo) {
        Price newPrice = priceService.changePriceIntervalById(priceId, newEffectiveFrom, newEffectiveTo);
        return ResponseEntity.status(HttpStatus.OK).body(PriceResponse.from(newPrice));
    }
    
    @DeleteMapping
    public ResponseEntity<PriceResponse> deleteNonPastPriceById(
        @RequestParam(required = true) UUID priceId) {
        priceService.deleteNonPastPriceById(priceId);
        return ResponseEntity.noContent().build();
    }
}
