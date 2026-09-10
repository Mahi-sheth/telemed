package com.mediconnect.telemed.exception;

import java.math.BigDecimal;

public class InsufficientBalanceException extends PaymentException {

    public InsufficientBalanceException(BigDecimal balance, BigDecimal amount) {
        super("Account balance $" + balance + " is less than payment amount $" + amount, 422);
    }
}
