package com.marshall.pricing_core_service.service;

public class NeedAtleastOneTimeException extends RuntimeException{
    public NeedAtleastOneTimeException(String message) {
        super(message);
    }
}
