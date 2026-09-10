package com.mediconnect.telemed.repository;

import com.mediconnect.telemed.entity.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, String> {
    Optional<IdempotencyKey> findByIdempotencyKeyAndExpiresAtAfter(String idempotencyKey, Instant now);
}
