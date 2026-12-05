package com.marshall.pricing_core_service.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.marshall.pricing_core_service.repository.PriceRepository;
import com.marshall.pricing_core_service.repository.ProductRepository;
import com.marshall.pricing_core_service.repository.StoreRepository;

import com.marshall.pricing_core_service.domain.Actor;
import com.marshall.pricing_core_service.domain.Price;

@Service 
public class PriceService {
    
    private final PriceRepository priceRepository;
    private final ProductRepository productRepository;
    private final StoreRepository storeRepository;

    public PriceService(
        PriceRepository priceRepository,
        ProductRepository productRepository,
        StoreRepository storeRepository
    ) 
    {
        this.priceRepository = priceRepository;
        this.productRepository = productRepository;
        this.storeRepository = storeRepository;
    }

    @Transactional
    public Price createPrice(
        String sku, 
        String storeNumber, 
        BigDecimal price,
        Actor actor,
        Instant effectiveFrom,
        Instant effectiveTo)
    {
        /*
        priceRepository.acquireTableLock(Prices);
        
        boolean hasOverlap = priceRepository.checkOverlap(effectiveFrom, effectiveTo);

        if (hasOverlap) {
            //Throw exception
        }
        */

        UUID productId = productRepository
                .findIdBySku(sku)
                .orElseThrow(() -> new CouldNotFindException("Could not find Id with SKU"));

        UUID storeId = storeRepository
                .findIdByStoreNumber(storeNumber)
                .orElseThrow(() -> new CouldNotFindException("Could not find Id with Store Number"));

        BigDecimal costAtSubmission = productRepository
                .findCostBySku(sku)
                .orElseThrow(() -> new CouldNotFindException("Could not find Cost with SKU"));

        Price newPrice = new Price(productId, storeId, price, costAtSubmission, effectiveFrom, effectiveTo, actor);
        return priceRepository.save(newPrice);
    }
    
}
