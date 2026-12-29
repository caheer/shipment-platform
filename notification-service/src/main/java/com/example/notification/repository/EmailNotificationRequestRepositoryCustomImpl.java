package com.example.notification.repository;

import com.example.notification.model.NotificationStatus;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class EmailNotificationRequestRepositoryCustomImpl
        implements EmailNotificationRequestRepositoryCustom {

    private final EntityManager entityManager;

    public EmailNotificationRequestRepositoryCustomImpl(
            EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public int insertIfAbsent(UUID idempotencyKey, UUID shipmentId) {

        return entityManager.createQuery("""
                insert into EmailNotificationRequest (
                    idempotencyKey, shipmentId, status
                )
                values (
                    :idempotencyKey, :shipmentId, :status
                )
                on conflict (idempotencyKey) do nothing
                """)
                .setParameter("idempotencyKey", idempotencyKey)
                .setParameter("shipmentId", shipmentId)
                .setParameter("status", NotificationStatus.PROCESSING)
                .executeUpdate();
    }
}