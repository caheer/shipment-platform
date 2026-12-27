package com.example.shipment.service;

import com.example.shipment.client.NotificationRestClient;
import com.example.shipment.dto.notification.SendShimpentEmailNotificationRequestDto;
import com.example.shipment.model.Shipment;
import org.springframework.stereotype.Service;

@Service
public class ShipmentEmailNotificationService {

    private final NotificationRestClient notificationRestClient;


    public ShipmentEmailNotificationService(NotificationRestClient notificationRestClient) {
        this.notificationRestClient = notificationRestClient;
    }

    public void sendShimpentEmailNotification(Shipment shipment) {

        SendShimpentEmailNotificationRequestDto sendShimpentEmailNotificationRequestDto = new SendShimpentEmailNotificationRequestDto(shipment.getShipmentId(),
                shipment.getShipmentName(), shipment.getShipmentStatus(), shipment.getShipmentDescription());

        notificationRestClient.sendShimpentEmailNotification(sendShimpentEmailNotificationRequestDto);

    }
}
