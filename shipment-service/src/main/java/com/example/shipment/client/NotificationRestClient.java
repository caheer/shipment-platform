package com.example.shipment.client;

import com.example.shipment.dto.notification.SendNotificationRequestDto;
import org.springframework.stereotype.Component;

@Component
public class NotificationRestClient {


    public void sendNotification(SendNotificationRequestDto sendNotificationRequestDto) {
        System.out.println(sendNotificationRequestDto);
    }
}
