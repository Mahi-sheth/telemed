package com.mediconnect.telemed.dto;

public class LoginResponse {

    private String token;
    private String role;
    private Long userId;
    private Long patientId;
    private Long doctorId;

    public LoginResponse(String token, String role, Long userId, Long patientId, Long doctorId) {
        this.token = token;
        this.role = role;
        this.userId = userId;
        this.patientId = patientId;
        this.doctorId = doctorId;
    }

    public String getToken() {
        return token;
    }

    public String getRole() {
        return role;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getPatientId() {
        return patientId;
    }

    public Long getDoctorId() {
        return doctorId;
    }
}
