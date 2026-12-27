package com.example.shipment.client;

import com.example.shipment.dto.notification.SendShimpentEmailNotificationRequestDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

@Component
public class NotificationRestClient {

    private final RestClient restClient;
    private static final Logger log = LoggerFactory.getLogger(NotificationRestClient.class);


    public NotificationRestClient(
            RestClient.Builder builder,
            @Value("${services.notification.base-url}") String baseUrl) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public void sendShimpentEmailNotification(SendShimpentEmailNotificationRequestDto request) {

        try {
            ResponseEntity<Void> response = restClient.post()
                    .uri("/api/notifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Response status: {}", response.getStatusCode());
            log.info("Response headers: {}", response.getHeaders());

        } catch (HttpServerErrorException e) {

            log.error("Exception class: {}", e.getClass());
            log.error("Response status: {}", e.getStatusCode());
            log.error("Response headers: {}", e.getResponseHeaders());
            log.error("Response body: {}", e.getResponseBodyAsString());
            log.error("Exception message: {}", e.getMessage());
            log.error("Exception cause: {}", e.getCause());

            throw e;
        }
    }

}