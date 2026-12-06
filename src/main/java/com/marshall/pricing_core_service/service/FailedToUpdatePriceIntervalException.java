package com.marshall.pricing_core_service.service;

public class FailedToUpdatePriceIntervalException extends RuntimeException{
    public FailedToUpdatePriceIntervalException(String message) {
        super(message);
    }
}
