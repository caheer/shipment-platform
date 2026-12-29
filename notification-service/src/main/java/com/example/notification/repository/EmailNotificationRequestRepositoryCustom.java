package com.example.notification.repository;

import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface EmailNotificationRequestRepositoryCustom {

    int insertIfAbsent(
            UUID idempotencyKey,
            UUID shipmentId
    );
}