package com.example.notification.service;

import com.example.notification.dto.SendNotificationRequestDto;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public void sendNotification(SendNotificationRequestDto request) {

        log.info("Processing notification for shipment {}",
                request.shipmentId());

/*        log.info("Simulating email notification for shipment {} "
                        + "with status {}",
                request.shipmentName(),
                request.shipmentStatus());

        log.info("Notification processed successfully");*/

        throw new IllegalStateException("Simulated notification failure");
    }
}