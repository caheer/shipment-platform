package com.example.notification.repository;

import com.example.notification.model.EmailNotificationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface EmailNotificationRequestRepository
        extends JpaRepository<EmailNotificationRequest, UUID>,
        EmailNotificationRequestRepositoryCustom {
}