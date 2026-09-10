-- Payment tables + idempotency support

CREATE TABLE payments (
    payment_id      UUID PRIMARY KEY,
    patient_id      BIGINT NOT NULL REFERENCES patients (id),
    doctor_id       BIGINT NOT NULL REFERENCES doctors (id),
    amount          DECIMAL(12, 2) NOT NULL,
    currency        VARCHAR(10) NOT NULL DEFAULT 'USD',
    status          VARCHAR(20) NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    idempotency_key VARCHAR(128) UNIQUE
);

CREATE INDEX idx_payments_idempotency_key ON payments (idempotency_key);

CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(128) PRIMARY KEY,
    patient_id      BIGINT NOT NULL REFERENCES patients (id),
    payment_id      UUID REFERENCES payments (payment_id),
    response_data   TEXT,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    expires_at      TIMESTAMP NOT NULL
);

CREATE INDEX idx_idempotency_keys_key ON idempotency_keys (idempotency_key);
