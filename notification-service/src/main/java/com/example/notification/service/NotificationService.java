package com.example.notification.service;

import com.example.notification.dto.SendNotificationRequestDto;
import com.example.notification.model.EmailNotificationRequest;
import com.example.notification.model.NotificationOutcome;
import com.example.notification.model.NotificationStatus;
import com.example.notification.repository.EmailNotificationRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationService {

    private final EmailNotificationRequestRepository repository;

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public NotificationService(EmailNotificationRequestRepository repository) {
        this.repository = repository;
    }

    public NotificationOutcome sendNotification(
            SendNotificationRequestDto request,
            UUID idempotencyKey) {

        Instant leaseUntil = Instant.now().plusSeconds(30);
        int inserted = repository.claimIfAbsent(idempotencyKey, request.shipmentId(), leaseUntil);

        if (inserted == 0) {
            EmailNotificationRequest existing = repository.findById(idempotencyKey).orElseThrow();
            if (existing.getStatus() == NotificationStatus.COMPLETED) {
                return NotificationOutcome.ALREADY_COMPLETED;
            }
            if (!repository.reclaimIfStale(idempotencyKey, leaseUntil)) {
                return NotificationOutcome.IN_PROGRESS;
            }
        }

        try {
            log.info("Notification sent for shipment {}", request.shipmentId());
            repository.markCompleted(idempotencyKey);
            return NotificationOutcome.CREATED;
        } catch (RuntimeException ex) {
            repository.markFailed(idempotencyKey);
            throw ex;
            // if  mail client throws MessagingException or IOException etc, the caught exception should be expanded
        }
    }

}