package com.mediconnect.telemed.exception;

public class PaymentException extends RuntimeException {

    private final int status;

    public PaymentException(String message, int status) {
        super(message);
        this.status = status;
    }

    public PaymentException(String message, int status, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
