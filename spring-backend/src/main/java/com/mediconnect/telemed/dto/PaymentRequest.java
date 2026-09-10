package com.mediconnect.telemed.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mediconnect.telemed.validation.ValidateAmount;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class PaymentRequest {

    @NotBlank
    @JsonProperty("idempotency_key")
    private String idempotencyKey;

    @NotNull
    @JsonProperty("patient_id")
    private Long patientId;

    @NotNull
    @JsonProperty("doctor_id")
    private Long doctorId;

    @NotNull
    @Positive
    @ValidateAmount
    private BigDecimal amount;

    private String currency = "USD";

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }
}
