package com.mediconnect.telemed;

import com.mediconnect.telemed.dto.PaymentRequest;
import com.mediconnect.telemed.dto.PaymentResponse;
import com.mediconnect.telemed.entity.Doctor;
import com.mediconnect.telemed.entity.Patient;
import com.mediconnect.telemed.entity.PaymentStatus;
import com.mediconnect.telemed.entity.Role;
import com.mediconnect.telemed.entity.User;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class TestData {

    public static final BigDecimal PATIENT_BALANCE = new BigDecimal("1000.00");
    public static final BigDecimal PAYMENT_AMOUNT = new BigDecimal("500.00");

    private TestData() {
    }

    public static User patientUser() {
        User user = new User();
        user.setId(10L);
        user.setEmail("patient@mediconnect.in");
        user.setPassword("encoded");
        user.setRole(Role.PATIENT);
        user.setName("Test Patient");
        user.setActive(true);
        return user;
    }

    public static Patient patient() {
        Patient patient = new Patient();
        patient.setId(1L);
        patient.setUserId(10L);
        patient.setName("Test Patient");
        patient.setBalance(PATIENT_BALANCE);
        return patient;
    }

    public static Doctor doctor() {
        Doctor doctor = new Doctor();
        doctor.setId(2L);
        doctor.setUserId(20L);
        doctor.setName("Test Doctor");
        doctor.setSpeciality("General");
        return doctor;
    }

    public static PaymentRequest paymentRequest() {
        PaymentRequest request = new PaymentRequest();
        request.setIdempotencyKey("unique-key-123");
        request.setPatientId(1L);
        request.setDoctorId(2L);
        request.setAmount(PAYMENT_AMOUNT);
        request.setCurrency("USD");
        return request;
    }

    public static PaymentResponse paymentResponse() {
        return new PaymentResponse(UUID.randomUUID().toString(), PaymentStatus.SUCCESS, PAYMENT_AMOUNT, Instant.now());
    }
}
