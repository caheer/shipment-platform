package com.example.notification.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_notification_requests")
@Setter
@Getter
public class EmailNotificationRequest {

    protected EmailNotificationRequest() {
    }

    @Id
    @Column(name = "idempotency_key", nullable = false)
    private UUID idempotencyKey;

    @Column(name = "shipment_id", nullable = false)
    private UUID shipmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    // constructors, getters, setters
}