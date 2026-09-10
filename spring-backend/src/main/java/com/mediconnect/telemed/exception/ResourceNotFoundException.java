package com.mediconnect.telemed.exception;

public class ResourceNotFoundException extends PaymentException {

    public ResourceNotFoundException(String message) {
        super(message, 404);
    }
}
