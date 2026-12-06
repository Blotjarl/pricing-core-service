package com.marshall.pricing_core_service.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestParam;

import com.marshall.pricing_core_service.domain.Actor;
import com.marshall.pricing_core_service.domain.Price;
import com.marshall.pricing_core_service.repository.PriceRepository;
import com.marshall.pricing_core_service.repository.ProductRepository;
import com.marshall.pricing_core_service.repository.StoreRepository;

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

    public List<Price> findCurrentPriceBySkuAndOrStoreNumber(String sku, String storeNumber) {
        UUID productId = null;
        if (sku != null) {
            productId = productRepository
                    .findIdBySku(sku)
                    .orElseThrow(() -> new CouldNotFindException
                    ("Could not find Id with SKU"));
        }
        UUID storeId = null;
        if (storeNumber != null) {
            storeId = storeRepository
                    .findIdByStoreNumber(storeNumber)
                    .orElseThrow(() -> new CouldNotFindException
                    ("Could not find Id with Store Number"));
        }
        Instant now = Instant.now();
        return priceRepository.findCurrentPriceBySkuAndOrStoreNumber(productId, storeId, now);
    }

    public List<Price> findPriceHistoryBySkuAndOrStoreNumber(String sku, String storeNumber) {
        UUID productId = null;
        if (sku != null) {
            productId = productRepository
                    .findIdBySku(sku)
                    .orElseThrow(() -> new CouldNotFindException
                    ("Could not find Id with SKU"));
        }
        UUID storeId = null;
        if (storeNumber != null) {
            storeId = storeRepository
                    .findIdByStoreNumber(storeNumber)
                    .orElseThrow(() -> new CouldNotFindException
                    ("Could not find Id with Store Number"));
        }
        return priceRepository.findPriceHistoryBySkuAndOrStoreNumber(productId, storeId);
    }
    
    public List<Price> findPriceAtPointInTimeBySkuAndOrStoreNumber(Instant time, String sku, String storeNumber) {
        UUID productId = null;
        if (sku != null) {
            productId = productRepository
                    .findIdBySku(sku)
                    .orElseThrow(() -> new CouldNotFindException
                    ("Could not find Id with SKU"));
        }
        UUID storeId = null;
        if (storeNumber != null) {
            storeId = storeRepository
                    .findIdByStoreNumber(storeNumber)
                    .orElseThrow(() -> new CouldNotFindException
                    ("Could not find Id with Store Number"));
        }
        return priceRepository.findPriceAtPointInTimeBySkuAndOrStoreNumber(productId, storeId, time);
    }

    @Transactional
    public Price changeCurrentPriceBySkuAndStoreNumber(String sku, String storeNumber, BigDecimal price) {
        UUID productId = productRepository
            .findIdBySku(sku)
            .orElseThrow(() -> new CouldNotFindException
            ("Could not find Id with SKU"));
        UUID storeId = storeRepository
            .findIdByStoreNumber(storeNumber)
            .orElseThrow(() -> new CouldNotFindException
            ("Could not find Id with Store Number"));
        Instant now = Instant.now();
        Price newPrice = priceRepository
            .findPriceBySkuAndStoreNumberAndTime(productId, storeId, now)
            .orElseThrow(() -> new CouldNotFindException
            ("Could not find price record with SKU and StoreNumber"));
        newPrice.setPrice(price);
        return priceRepository.save(newPrice);
    }

    @Transactional
    public Boolean deleteNonPastPriceById(UUID priceId){
        Price priceInQuestion = priceRepository
            .findPriceById(priceId)
            .orElseThrow(() -> new CouldNotFindException
            ("Could not find price to delete"));
        if (priceInQuestion.getEffectiveTo().isBefore(Instant.now())){
            throw new CannotDeleteHistoricPriceException("Cannot delete past price");
        }

        int rowsDeleted = priceRepository.deleteNonPastPriceById(priceId);

        if (rowsDeleted == 0) {
            throw new CouldNotFindException("Could not find price to delete");
        }
        else {
            return true;
        }
    }
    @Transactional
    public Price changePriceIntervalById(UUID priceId, Instant newEffectiveFrom, Instant newEffectiveTo) {
        if (newEffectiveFrom == null && newEffectiveTo == null) {
            throw new NeedAtleastOneTimeException("Error: Need atleast one time to change");
        }
        Price priceInQuestion = priceRepository
            .findPriceById(priceId)
            .orElseThrow(() -> new CouldNotFindException
            ("Could not find price to update"));
        if (priceInQuestion.getEffectiveTo().isBefore(Instant.now())){
            throw new CannotDeleteHistoricPriceException("Cannot change past price");
        }
        if (newEffectiveFrom != null && priceInQuestion.getEffectiveFrom().isBefore(Instant.now())) {
            throw new CannotDeleteHistoricPriceException("Cannot change effectiveFrom on a past time");
        }
        int rows = priceRepository.changePriceIntervalById(priceId, newEffectiveFrom, newEffectiveTo);
        if (rows == 0) {
            throw new FailedToUpdatePriceIntervalException("Failed to update price, zero rows updated");
        }
        return priceRepository.findPriceById(priceId).
            orElseThrow(() -> new CouldNotFindException
            ("Could not find price to update"));
    }
}
