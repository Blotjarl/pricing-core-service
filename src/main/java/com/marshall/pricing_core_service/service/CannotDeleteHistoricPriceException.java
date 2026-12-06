package com.marshall.pricing_core_service.service;

public class CannotDeleteHistoricPriceException extends RuntimeException{
    public CannotDeleteHistoricPriceException(String message) {
        super(message);
    }
}
