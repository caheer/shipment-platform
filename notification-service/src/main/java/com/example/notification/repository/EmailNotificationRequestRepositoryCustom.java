package com.example.notification.repository;

import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
public interface EmailNotificationRequestRepositoryCustom {

    int claimIfAbsent(UUID idempotencyKey, UUID shipmentId, Instant leaseUntil);
    boolean reclaimIfStale(UUID idempotencyKey, Instant leaseUntil);
    void markCompleted(UUID idempotencyKey);
    void markFailed(UUID idempotencyKey);
}

