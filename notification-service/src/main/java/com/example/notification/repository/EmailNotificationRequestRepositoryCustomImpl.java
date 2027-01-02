package com.example.notification.repository;

import com.example.notification.model.NotificationStatus;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

@Repository
public class EmailNotificationRequestRepositoryCustomImpl
        implements EmailNotificationRequestRepositoryCustom {

    private final JdbcTemplate jdbcTemplate;

    public EmailNotificationRequestRepositoryCustomImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public int claimIfAbsent(UUID idempotencyKey, UUID shipmentId, Instant leaseUntil) {
        return jdbcTemplate.update("""
            INSERT INTO email_notification_requests (
                idempotency_key, shipment_id, status, locked_until
            )
            VALUES (?, ?, ?, ?)
            ON CONFLICT (idempotency_key) DO NOTHING
            """,
                idempotencyKey,
                shipmentId,
                NotificationStatus.PROCESSING.name(),
                Timestamp.from(leaseUntil)
        );
    }

    @Override
    @Transactional
    public boolean reclaimIfStale(UUID idempotencyKey, Instant leaseUntil) {
        int updated = jdbcTemplate.update("""
            UPDATE email_notification_requests
            SET status = ?, locked_until = ?
            WHERE idempotency_key = ?
              AND (
                  status = ?
                  OR (status = ? AND (locked_until IS NULL OR locked_until <= ?))
              )
            """,
                NotificationStatus.PROCESSING.name(),
                Timestamp.from(leaseUntil),
                idempotencyKey,
                NotificationStatus.FAILED.name(),
                NotificationStatus.PROCESSING.name(),
                Timestamp.from(Instant.now())
        );
        return updated > 0;
    }

    @Override
    @Transactional
    public void markCompleted(UUID idempotencyKey) {
        jdbcTemplate.update("""
            UPDATE email_notification_requests
            SET status = ?, locked_until = NULL
            WHERE idempotency_key = ?
              AND status = ?
            """,
                NotificationStatus.COMPLETED.name(),
                idempotencyKey,
                NotificationStatus.PROCESSING.name()
        );
    }

    @Override
    @Transactional
    public void markFailed(UUID idempotencyKey) {
        jdbcTemplate.update("""
            UPDATE email_notification_requests
            SET status = ?, locked_until = NULL
            WHERE idempotency_key = ?
              AND status = ?
            """,
                NotificationStatus.FAILED.name(),
                idempotencyKey,
                NotificationStatus.PROCESSING.name()
        );
    }
}
