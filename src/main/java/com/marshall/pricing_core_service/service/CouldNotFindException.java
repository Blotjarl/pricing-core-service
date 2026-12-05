package com.marshall.pricing_core_service.service;

public class CouldNotFindException extends RuntimeException{
    public CouldNotFindException(String message) {
        super(message);
    }
}
