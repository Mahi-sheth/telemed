package com.mediconnect.telemed.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mediconnect.telemed.TestData;
import com.mediconnect.telemed.dto.PaymentRequest;
import com.mediconnect.telemed.dto.PaymentResponse;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PatientRepository patientRepository;
    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private IdempotencyKeyRepository idempotencyKeyRepository;
    @Mock
    private IdempotencyService idempotencyService;
    @Mock
    private RateLimiterService rateLimiterService;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        paymentService = new PaymentService(
                patientRepository,
                doctorRepository,
                paymentRepository,
                idempotencyKeyRepository,
                idempotencyService,
                rateLimiterService,
                objectMapper
        );
    }

    @Test
    void testSuccessfulPayment() {
        PaymentRequest request = TestData.paymentRequest();
        Patient patient = TestData.patient();
        when(idempotencyService.getFromCache(request.getIdempotencyKey())).thenReturn(null);
        when(idempotencyKeyRepository.findByIdempotencyKeyAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.empty());
        when(paymentRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(rateLimiterService.checkRateLimit(eq("patient"), eq("1"), anyInt())).thenReturn(true);
        when(rateLimiterService.checkRateLimit(eq("doctor"), eq("2"), anyInt())).thenReturn(true);
        when(patientRepository.existsById(1L)).thenReturn(true);
        when(doctorRepository.findById(2L)).thenReturn(Optional.of(TestData.doctor()));
        when(patientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(patient));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = paymentService.processPayment(request);

        assertEquals(PaymentStatus.SUCCESS, response.getStatus());
        assertEquals(TestData.PAYMENT_AMOUNT, response.getAmount());
        assertEquals(new BigDecimal("500.00"), patient.getBalance());
        verify(idempotencyService).saveToCache(eq(request.getIdempotencyKey()), any(PaymentResponse.class), any());
        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());
        assertEquals(PaymentStatus.SUCCESS, paymentCaptor.getValue().getStatus());
    }

    @Test
    void testInsufficientBalance() {
        PaymentRequest request = TestData.paymentRequest();
        Patient patient = TestData.patient();
        patient.setBalance(new BigDecimal("100.00"));
        when(idempotencyService.getFromCache(anyString())).thenReturn(null);
        when(idempotencyKeyRepository.findByIdempotencyKeyAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.empty());
        when(paymentRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(rateLimiterService.checkRateLimit(anyString(), anyString(), anyInt())).thenReturn(true);
        when(patientRepository.existsById(1L)).thenReturn(true);
        when(doctorRepository.findById(2L)).thenReturn(Optional.of(TestData.doctor()));
        when(patientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(patient));

        assertThrows(InsufficientBalanceException.class, () -> paymentService.processPayment(request));
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void testInvalidAmount() {
        PaymentRequest request = TestData.paymentRequest();
        request.setAmount(new BigDecimal("-10"));
        assertThrows(InvalidPaymentAmountException.class, () -> paymentService.processPayment(request));
    }

    @Test
    void testDuplicatePayment() {
        PaymentRequest request = TestData.paymentRequest();
        PaymentResponse cached = TestData.paymentResponse();
        when(idempotencyService.getFromCache(request.getIdempotencyKey())).thenReturn(cached);

        PaymentResponse first = paymentService.processPayment(request);
        PaymentResponse second = paymentService.processPayment(request);

        assertEquals(cached.getPaymentId(), first.getPaymentId());
        assertEquals(cached.getPaymentId(), second.getPaymentId());
        verify(patientRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void testRateLimitExceeded() {
        PaymentRequest request = TestData.paymentRequest();
        when(idempotencyService.getFromCache(anyString())).thenReturn(null);
        when(idempotencyKeyRepository.findByIdempotencyKeyAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.empty());
        when(paymentRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(rateLimiterService.checkRateLimit(eq("patient"), eq("1"), eq(100))).thenReturn(false);

        assertThrows(RateLimitExceededException.class, () -> paymentService.processPayment(request));
    }

    @Test
    void testDoctorNotFound() {
        PaymentRequest request = TestData.paymentRequest();
        when(idempotencyService.getFromCache(anyString())).thenReturn(null);
        when(idempotencyKeyRepository.findByIdempotencyKeyAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.empty());
        when(paymentRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(rateLimiterService.checkRateLimit(anyString(), anyString(), anyInt())).thenReturn(true);
        when(patientRepository.existsById(1L)).thenReturn(true);
        when(doctorRepository.findById(2L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> paymentService.processPayment(request));
    }
}
