package com.example.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SendNotificationRequestDto(

        @NotNull
        UUID shipmentId,

        @NotBlank
        String shipmentName,

        @NotBlank
        String shipmentStatus,

        String shipmentDescription

) {
}