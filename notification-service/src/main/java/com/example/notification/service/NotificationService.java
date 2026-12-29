package com.example.notification.service;

import com.example.notification.dto.SendNotificationRequestDto;
import com.example.notification.model.EmailNotificationRequest;
import com.example.notification.model.NotificationStatus;
import com.example.notification.repository.EmailNotificationRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class NotificationService {

    private final EmailNotificationRequestRepository repository;

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public NotificationService(EmailNotificationRequestRepository repository) {
        this.repository = repository;
    }

    public void sendNotification(
            SendNotificationRequestDto request,
            UUID idempotencyKey) {

        int inserted = repository.insertIfAbsent(
                idempotencyKey,
                request.shipmentId()
        );

        if (inserted == 0) {
            log.info("Notification key already exists: {}", idempotencyKey);
            return;
        }

        // Simulate sending the email
        log.info("Notification sent for shipment {}", request.shipmentId());

        EmailNotificationRequest notificationRequest =
                repository.findById(idempotencyKey)
                        .orElseThrow();

        notificationRequest.setStatus(NotificationStatus.COMPLETED);

        repository.save(notificationRequest);
    }
}