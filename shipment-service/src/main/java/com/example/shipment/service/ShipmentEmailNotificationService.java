package com.example.shipment.service;

import com.example.shipment.client.NotificationRestClient;
import com.example.shipment.dto.notification.SendShipmentEmailNotificationRequestDto;
import com.example.shipment.model.Shipment;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ShipmentEmailNotificationService {

    private final NotificationRestClient notificationRestClient;


    public ShipmentEmailNotificationService(NotificationRestClient notificationRestClient) {
        this.notificationRestClient = notificationRestClient;
    }

    // ShipmentEmailNotificationService.java
    public void sendShipmentEmailNotification(Shipment shipment, UUID idempotencyKey) {
        SendShipmentEmailNotificationRequestDto request =
                new SendShipmentEmailNotificationRequestDto(
                        shipment.getShipmentId(),
                        shipment.getShipmentName(),
                        shipment.getShipmentStatus(),
                        shipment.getShipmentDescription()
                );

        notificationRestClient.sendShipmentEmailNotification(request, idempotencyKey);
    }
}
