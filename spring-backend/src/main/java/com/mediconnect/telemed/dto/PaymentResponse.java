package com.mediconnect.telemed.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mediconnect.telemed.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public class PaymentResponse {

    @JsonProperty("payment_id")
    private String paymentId;

    private PaymentStatus status;

    private BigDecimal amount;

    private Instant timestamp;

    public PaymentResponse() {
    }

    public PaymentResponse(String paymentId, PaymentStatus status, BigDecimal amount, Instant timestamp) {
        this.paymentId = paymentId;
        this.status = status;
        this.amount = amount;
        this.timestamp = timestamp;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
