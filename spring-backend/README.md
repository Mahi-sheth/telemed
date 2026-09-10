# MediConnect Spring Boot payment API

This module is the Spring Boot (Java 17) payment service: PostgreSQL, Redis idempotency, JWT, and rate limiting.

## Local setup

```bash
cd spring-backend
docker compose up -d postgres redis
mvn spring-boot:run
```

Demo login:

- email: `patient@mediconnect.in`
- password: `password`
- seeded balance: `$1000`

## Checklist

1. `POST /api/auth/login` → JWT (15 minutes)
2. `POST /api/payments` with `Authorization: Bearer <token>`
3. Repeat the same `idempotency_key` → cached response, no second charge
4. Amount greater than balance → `422`
5. No JWT → `401`
6. 101st unique payment in an hour for the same patient → `429`
7. `mvn test` and `mvn jacoco:check` (PaymentService line coverage ≥ 80%)
