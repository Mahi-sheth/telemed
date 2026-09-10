package com.mediconnect.telemed.controller;

import com.mediconnect.telemed.dto.LoginRequest;
import com.mediconnect.telemed.dto.LoginResponse;
import com.mediconnect.telemed.entity.Role;
import com.mediconnect.telemed.entity.User;
import com.mediconnect.telemed.repository.DoctorRepository;
import com.mediconnect.telemed.repository.PatientRepository;
import com.mediconnect.telemed.repository.UserRepository;
import com.mediconnect.telemed.security.JwtTokenProvider;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public LoginController(
            UserRepository userRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!user.isActive() || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        Long patientId = null;
        Long doctorId = null;
        if (user.getRole() == Role.PATIENT) {
            patientId = patientRepository.findByUserId(user.getId()).map(p -> p.getId()).orElse(null);
        } else if (user.getRole() == Role.DOCTOR) {
            doctorId = doctorRepository.findByUserId(user.getId()).map(d -> d.getId()).orElse(null);
        }

        String token = jwtTokenProvider.generateToken(user.getId(), user.getRole(), patientId, doctorId);
        return ResponseEntity.ok(new LoginResponse(token, user.getRole().name(), user.getId(), patientId, doctorId));
    }
}
