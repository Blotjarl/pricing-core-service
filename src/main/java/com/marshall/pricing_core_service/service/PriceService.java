package com.marshall.pricing_core_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.marshall.pricing_core_service.repository.PriceRepository;
import com.marshall.pricing_core_service.repository.ProductRepository;
import com.marshall.pricing_core_service.repository.StoreRepository;

@Service 
public class PriceService {
    
    private final PriceRepository priceRepository;
    private final ProductRepository productRepository;
    private final StoreRepository storeRepository;

    public PriceService(PriceRepository priceRepository, ProductRepository productRepository, StoreRepository storeRepository) {
        this.priceRepository = priceRepository;
        this.productRepository = productRepository;
        this.storeRepository = storeRepository;
    }

    @Transactional
    public Price createPrice(String productName, String storeNumber, BigDecimal price, Actor actor){
        //Implementation tbd
    }
    
}
