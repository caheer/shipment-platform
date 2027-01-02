package com.example.notification.controller;

import com.example.notification.dto.NotificationDto;
import com.example.notification.dto.SendNotificationRequestDto;
import com.example.notification.model.NotificationOutcome;
import com.example.notification.repository.NotificationRepository;
import com.example.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationRepository repository;
    private final NotificationService notificationService;

    public NotificationController(NotificationRepository repository, NotificationService notificationService) {
        this.repository = repository;
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationDto> recentNotifications() {
        return repository.findRecent();
    }

    @PostMapping
    public ResponseEntity<Void> sendNotification(
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody SendNotificationRequestDto request) {

        NotificationOutcome outcome = notificationService.sendNotification(request, idempotencyKey);
        if (outcome == NotificationOutcome.IN_PROGRESS) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        return ResponseEntity.noContent().build();
    }
}
