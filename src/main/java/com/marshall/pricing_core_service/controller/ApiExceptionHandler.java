package com.marshall.pricing_core_service.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.marshall.pricing_core_service.dto.ErrorResponse;
import com.marshall.pricing_core_service.service.CannotDeleteHistoricPriceException;
import com.marshall.pricing_core_service.service.CouldNotFindException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(CouldNotFindException.class)
    public ResponseEntity<ErrorResponse> handleCouldNotFindException(CouldNotFindException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("Error: Price Time Intervals Overlapping"));
    }

    @ExceptionHandler(CannotDeleteHistoricPriceException.class)
    public ResponseEntity<ErrorResponse> handleCannotDeleteHistoricPriceException(CannotDeleteHistoricPriceException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(ex.getMessage()));
    }
}