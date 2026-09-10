package com.mediconnect.telemed.config;

import com.mediconnect.telemed.entity.Doctor;
import com.mediconnect.telemed.entity.Patient;
import com.mediconnect.telemed.entity.Role;
import com.mediconnect.telemed.entity.User;
import com.mediconnect.telemed.repository.DoctorRepository;
import com.mediconnect.telemed.repository.PatientRepository;
import com.mediconnect.telemed.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Profile("!test")
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            UserRepository userRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }

        User patientUser = new User();
        patientUser.setEmail("patient@mediconnect.in");
        patientUser.setPassword(passwordEncoder.encode("patient123"));
        patientUser.setRole(Role.PATIENT);
        patientUser.setName("Priya Ramesh");
        patientUser = userRepository.save(patientUser);

        Patient patient = new Patient();
        patient.setUserId(patientUser.getId());
        patient.setName("Priya Ramesh");
        patient.setBalance(new BigDecimal("5000000.00"));
        patientRepository.save(patient);

        User doctorUser = new User();
        doctorUser.setEmail("doctor@mediconnect.in");
        doctorUser.setPassword(passwordEncoder.encode("doctor123"));
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setName("Dr. Suresh Mehta");
        doctorUser = userRepository.save(doctorUser);

        Doctor doctor = new Doctor();
        doctor.setUserId(doctorUser.getId());
        doctor.setName("Dr. Suresh Mehta");
        doctor.setSpeciality("General Physician");
        doctorRepository.save(doctor);
    }
}
