package com.mediconnect.telemed;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediconnect.telemed.entity.Doctor;
import com.mediconnect.telemed.entity.Patient;
import com.mediconnect.telemed.entity.Role;
import com.mediconnect.telemed.entity.User;
import com.mediconnect.telemed.repository.DoctorRepository;
import com.mediconnect.telemed.repository.PatientRepository;
import com.mediconnect.telemed.repository.UserRepository;
import com.mediconnect.telemed.service.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PaymentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PatientRepository patientRepository;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long patientId;
    private Long doctorId;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        User user = new User();
        user.setEmail("patient@mediconnect.in");
        user.setPassword(passwordEncoder.encode("password"));
        user.setRole(Role.PATIENT);
        user.setName("Priya Ramesh");
        user = userRepository.save(user);

        Patient patient = new Patient();
        patient.setUserId(user.getId());
        patient.setName("Priya Ramesh");
        patient.setBalance(new BigDecimal("100000.00"));
        patient = patientRepository.save(patient);
        patientId = patient.getId();

        Doctor doctor = new Doctor();
        doctor.setName("Dr. Suresh Mehta");
        doctor.setSpeciality("General Physician");
        doctor = doctorRepository.save(doctor);
        doctorId = doctor.getId();

        String loginBody = objectMapper.writeValueAsString(Map.of(
                "email", "patient@mediconnect.in",
                "password", "password"
        ));
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void testCompletePaymentFlow() throws Exception {
        String body = paymentJson("key-" + UUID.randomUUID(), new BigDecimal("500.00"));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")))
                .andExpect(jsonPath("$.amount", is(500.0)));
    }

    @Test
    void testJWTAuthentication() throws Exception {
        String body = paymentJson("key-" + UUID.randomUUID(), new BigDecimal("500.00"));
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testIdempotencyWithRedis() throws Exception {
        String key = "idem-" + UUID.randomUUID();
        String body = paymentJson(key, new BigDecimal("500.00"));
        MvcResult first = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        String paymentId = objectMapper.readTree(first.getResponse().getContentAsString()).get("payment_id").asText();

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment_id", is(paymentId)))
                .andExpect(jsonPath("$.status", is("SUCCESS")));
    }

    @Test
    void testRateLimitWithRedis() throws Exception {
        for (int i = 0; i < RateLimiterService.PATIENT_LIMIT; i++) {
            mockMvc.perform(post("/api/payments")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(paymentJson("rl-" + i + "-" + UUID.randomUUID(), BigDecimal.ONE)))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson("rl-last-" + UUID.randomUUID(), BigDecimal.ONE)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error", is("Rate limit exceeded")))
                .andExpect(jsonPath("$.retry_after_seconds", is(3600)));
    }

    @Test
    void testInsufficientBalance() throws Exception {
        Patient patient = patientRepository.findById(patientId).orElseThrow();
        patient.setBalance(new BigDecimal("100.00"));
        patientRepository.save(patient);

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson("low-" + UUID.randomUUID(), new BigDecimal("500.00"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status", is(422)));
    }

    private String paymentJson(String key, BigDecimal amount) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "idempotency_key", key,
                "patient_id", patientId,
                "doctor_id", doctorId,
                "amount", amount,
                "currency", "USD"
        ));
    }
}
