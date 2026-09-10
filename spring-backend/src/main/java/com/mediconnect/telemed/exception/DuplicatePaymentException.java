package com.mediconnect.telemed.exception;

public class DuplicatePaymentException extends PaymentException {

    public DuplicatePaymentException(String idempotencyKey) {
        super("A payment with idempotency key already exists: " + idempotencyKey, 409);
    }
}
