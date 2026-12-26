package com.example.shipment.service;

import com.example.shipment.client.NotificationRestClient;
import com.example.shipment.dto.notification.SendNotificationRequestDto;
import com.example.shipment.model.Shipment;
import org.springframework.stereotype.Service;

@Service
public class ShipmentNotificationService {

    private final NotificationRestClient notificationRestClient;


    public ShipmentNotificationService(NotificationRestClient notificationRestClient) {
        this.notificationRestClient = notificationRestClient;
    }

    public void sendNotificationForShipment(Shipment shipment) {

        SendNotificationRequestDto sendNotificationRequestDto = new SendNotificationRequestDto(shipment.getShipmentId(),
                shipment.getShipmentName(), shipment.getShipmentStatus(), shipment.getShipmentDescription());

        notificationRestClient.sendNotification(sendNotificationRequestDto);
    }
}
