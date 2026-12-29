package com.example.shipment.dto.notification;

import com.example.shipment.model.ShipmentStatus;

import java.util.UUID;

public record SendShipmentEmailNotificationRequestDto(
        UUID shipmentId,
        String shipmentName,
        ShipmentStatus shipmentStatus,
        String shipmentDescription
) {
}
