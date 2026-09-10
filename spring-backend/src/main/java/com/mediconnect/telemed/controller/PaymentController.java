package com.mediconnect.telemed.controller;

import com.mediconnect.telemed.dto.PaymentRequest;
import com.mediconnect.telemed.dto.PaymentResponse;
import com.mediconnect.telemed.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    private final PaymentService paymentService;
    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody PaymentRequest request,
            @RequestAttribute("jwtPatientId") Long jwtPatientId
    ) {
        log.info("Received payment request for patient {}", request.getPatientId());

        if (!jwtPatientId.equals(request.getPatientId())) {
            throw new AccessDeniedException("A patient can only make payments from their own account");
        }
        return ResponseEntity.ok(paymentService.processPayment(request));
    }
}
