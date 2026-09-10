package com.mediconnect.telemed.interceptor;

import com.mediconnect.telemed.exception.RateLimitExceededException;
import com.mediconnect.telemed.security.JwtTokenProvider;
import com.mediconnect.telemed.service.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RateLimiterInterceptor implements HandlerInterceptor {

    private final RateLimiterService rateLimiterService;
    private final JwtTokenProvider jwtTokenProvider;

    public RateLimiterInterceptor(RateLimiterService rateLimiterService, JwtTokenProvider jwtTokenProvider) {
        this.rateLimiterService = rateLimiterService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!request.getRequestURI().endsWith("/api/payments") || !"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = request.getRemoteAddr();
        } else {
            ip = ip.split(",")[0].trim();
        }

        if (!rateLimiterService.checkRateLimit("ip", ip, RateLimiterService.IP_LIMIT)) {
            throw new RateLimitExceededException(RateLimiterService.WINDOW_SECONDS);
        }

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            if (jwtTokenProvider.validateToken(token)) {
                Long patientId = jwtTokenProvider.getPatientId(token);
                // Patient hourly cap is also enforced in PaymentService using the request body.
                if (patientId != null) {
                    request.setAttribute("jwtPatientId", patientId);
                }
            }
        }
        return true;
    }
}
