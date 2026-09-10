# MediConnect Telemedicine Platform

MediConnect is a telemedicine website with a static patient-facing frontend, a Python backend, and a Spring Boot payment service. The payment service adds PostgreSQL migrations, JWT login, balance deductions protected by database locks, Redis-backed idempotency, rate limiting, validation, tests, Docker support, and GitHub Actions CI.
<img width="956" height="442" alt="image" src="https://github.com/user-attachments/assets/c4c2b539-f8b8-414f-844d-11d79a2d74b7" />

## Project folders

- `frontend/` - existing website pages, CSS, and browser JavaScript.
- `backend/` - original Python backend and its MySQL schema.
- `spring-backend/` - new Java 17 payment API using PostgreSQL and Redis.
- `docs/` - beginner setup guide and interview explanation.
<img width="957" height="443" alt="image" src="https://github.com/user-attachments/assets/9912bd3f-6836-4ebf-8e42-e3a8028b387f" />
<img width="952" height="442" alt="image" src="https://github.com/user-attachments/assets/2037cbff-4a77-41de-b850-efe6d2806ab3" />
<img width="953" height="440" alt="image" src="https://github.com/user-attachments/assets/b6b1fce2-dba7-4846-b750-d944dd2d51f8" />

<img width="769" height="454" alt="image" src="https://github.com/user-attachments/assets/c2a8a3a2-ddb8-4a38-b731-92ba1741ef9d" />

## Start the complete project

1. Open `telemed-main` in VS Code and open Terminal > New Terminal.
2. Run `docker compose up --build`.
3. Open `http://localhost:8000`.
4. Login as `patient@mediconnect.in` with password `patient123`.
5. Book an appointment. The frontend charges the Spring payment API, creates the appointment through Flask, marks the MySQL doctor schedule slot booked, and mirrors the payment into MySQL.

Use `docker compose down` to stop every service. Use `docker compose down -v` only when you deliberately want to erase the local MySQL and PostgreSQL data.

## Payment API features

| Feature | What it provides |
|---|---|
| JWT authentication | Only logged-in patients can create payments; tokens expire after 15 minutes. |
| Pessimistic lock | Concurrent charges cannot spend the same balance twice. |
| Idempotency key | A retry returns the original response without a second charge. |
| Redis cache | Repeated idempotency checks are fast; PostgreSQL remains the fallback. |
| Rate limiting | 100 payments/hour/patient, 10,000/hour/doctor, 1,000/hour/IP. |
| Friendly errors | Clear 400, 401, 404, 422, and 429 responses. |

## Important architecture note

The Flask/MySQL service remains responsible for appointments, consultations, prescriptions, pharmacy, schedules, notifications, and dashboards. The Spring/PostgreSQL service is the payment ledger. After a successful payment and booking, Flask mirrors the payment by its gateway transaction ID into MySQL and creates notifications/activity records for the patient, doctor, and administrators.

## Screenshots

This repository does not contain captured website images yet, so placeholder screenshots would be misleading. The guide gives exact steps to capture the homepage, login page, and payment result under `docs/screenshots/` and link them here.

## Testing

From `spring-backend`:

```powershell
mvn test
mvn verify
```

GitHub Actions uses Java 17, enforces at least 80% PaymentService line coverage, packages the app, and builds its Docker image on every push to `main`.

MySQL is exposed on host port `3307` to avoid conflicts with an existing local MySQL installation. Inside Docker, the Flask service still uses MySQL port `3306`.
