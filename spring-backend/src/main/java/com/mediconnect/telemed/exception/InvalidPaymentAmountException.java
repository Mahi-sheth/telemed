package com.mediconnect.telemed.exception;

public class InvalidPaymentAmountException extends PaymentException {

    public InvalidPaymentAmountException(String message) {
        super(message, 400);
    }
}
