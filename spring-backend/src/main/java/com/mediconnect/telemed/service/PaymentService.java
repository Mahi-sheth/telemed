package com.mediconnect.telemed.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediconnect.telemed.dto.PaymentRequest;
import com.mediconnect.telemed.dto.PaymentResponse;
import com.mediconnect.telemed.entity.Doctor;
import com.mediconnect.telemed.entity.IdempotencyKey;
import com.mediconnect.telemed.entity.Patient;
import com.mediconnect.telemed.entity.Payment;
import com.mediconnect.telemed.entity.PaymentStatus;
import com.mediconnect.telemed.exception.InsufficientBalanceException;
import com.mediconnect.telemed.exception.InvalidPaymentAmountException;
import com.mediconnect.telemed.exception.RateLimitExceededException;
import com.mediconnect.telemed.exception.ResourceNotFoundException;
import com.mediconnect.telemed.repository.DoctorRepository;
import com.mediconnect.telemed.repository.IdempotencyKeyRepository;
import com.mediconnect.telemed.repository.PatientRepository;
import com.mediconnect.telemed.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PaymentRepository paymentRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final IdempotencyService idempotencyService;
    private final RateLimiterService rateLimiterService;
    private final ObjectMapper objectMapper;

    public PaymentService(
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            PaymentRepository paymentRepository,
            IdempotencyKeyRepository idempotencyKeyRepository,
            IdempotencyService idempotencyService,
            RateLimiterService rateLimiterService,
            ObjectMapper objectMapper
    ) {
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.paymentRepository = paymentRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.idempotencyService = idempotencyService;
        this.rateLimiterService = rateLimiterService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PaymentResponse processPayment(PaymentRequest request) {
        log.info("Payment attempt patientId={} doctorId={} amount={} key={}",
                request.getPatientId(), request.getDoctorId(), request.getAmount(), request.getIdempotencyKey());

        try {
            validateAmount(request.getAmount());

            // 1) Redis idempotency check (24h). If Redis is down this returns null.
            PaymentResponse cached = idempotencyService.getFromCache(request.getIdempotencyKey());
            if (cached != null) {
                log.info("Returning Redis-cached payment for key {}", request.getIdempotencyKey());
                return cached;
            }

            // 2) Database fallback for the same idempotency key
            PaymentResponse fromDb = loadFromDatabase(request.getIdempotencyKey());
            if (fromDb != null) {
                idempotencyService.saveToCache(request.getIdempotencyKey(), fromDb, Duration.ofHours(24));
                log.info("Returning database-cached payment for key {}", request.getIdempotencyKey());
                return fromDb;
            }

            if (!rateLimiterService.checkRateLimit("patient", String.valueOf(request.getPatientId()), RateLimiterService.PATIENT_LIMIT)) {
                throw new RateLimitExceededException(RateLimiterService.WINDOW_SECONDS);
            }
            if (!rateLimiterService.checkRateLimit("doctor", String.valueOf(request.getDoctorId()), RateLimiterService.DOCTOR_LIMIT)) {
                throw new RateLimitExceededException(RateLimiterService.WINDOW_SECONDS);
            }

            if (!patientRepository.existsById(request.getPatientId())) {
                throw new ResourceNotFoundException("Patient account was not found");
            }

            Doctor doctor = doctorRepository.findById(request.getDoctorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

            // 3) Lock the patient row, deduct balance, then create the payment
            Patient patient = patientRepository.findByIdForUpdate(request.getPatientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient account was not found"));

            if (patient.getBalance().compareTo(request.getAmount()) < 0) {
                throw new InsufficientBalanceException(patient.getBalance(), request.getAmount());
            }

            patient.setBalance(patient.getBalance().subtract(request.getAmount()));
            patientRepository.save(patient);

            Payment payment = new Payment();
            payment.setPaymentId(UUID.randomUUID());
            payment.setPatientId(patient.getId());
            payment.setDoctorId(doctor.getId());
            payment.setAmount(request.getAmount());
            payment.setCurrency(request.getCurrency() == null ? "USD" : request.getCurrency());
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setIdempotencyKey(request.getIdempotencyKey());
            payment.setCreatedAt(Instant.now());
            payment.setUpdatedAt(Instant.now());
            paymentRepository.save(payment);

            PaymentResponse response = new PaymentResponse(
                    payment.getPaymentId().toString(),
                    payment.getStatus(),
                    payment.getAmount(),
                    payment.getCreatedAt()
            );

            saveIdempotencyRecord(request, payment, response);
            idempotencyService.saveToCache(request.getIdempotencyKey(), response, Duration.ofHours(24));

            log.info("Payment succeeded paymentId={}", response.getPaymentId());
            return response;
        } catch (RuntimeException ex) {
            log.error("Payment failed for key {}", request.getIdempotencyKey(), ex);
            throw ex;
        }
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidPaymentAmountException("Payment amount must be greater than 0");
        }
    }

    private PaymentResponse loadFromDatabase(String idempotencyKey) {
        return idempotencyKeyRepository.findByIdempotencyKeyAndExpiresAtAfter(idempotencyKey, Instant.now())
                .map(IdempotencyKey::getResponseData)
                .map(this::readResponse)
                .orElseGet(() -> paymentRepository.findByIdempotencyKey(idempotencyKey)
                        .map(p -> new PaymentResponse(
                                p.getPaymentId().toString(),
                                p.getStatus(),
                                p.getAmount(),
                                p.getCreatedAt()
                        ))
                        .orElse(null));
    }

    private PaymentResponse readResponse(String json) {
        try {
            return objectMapper.readValue(json, PaymentResponse.class);
        } catch (JsonProcessingException e) {
            log.error("Could not parse cached payment JSON", e);
            return null;
        }
    }

    private void saveIdempotencyRecord(PaymentRequest request, Payment payment, PaymentResponse response) {
        try {
            IdempotencyKey record = new IdempotencyKey();
            record.setIdempotencyKey(request.getIdempotencyKey());
            record.setPatientId(request.getPatientId());
            record.setPaymentId(payment.getPaymentId());
            record.setResponseData(objectMapper.writeValueAsString(response));
            record.setCreatedAt(Instant.now());
            record.setExpiresAt(Instant.now().plus(Duration.ofHours(24)));
            idempotencyKeyRepository.save(record);
        } catch (JsonProcessingException e) {
            log.error("Could not store idempotency response JSON", e);
        }
    }
}
