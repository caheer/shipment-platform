package com.example.shipment.client;

import com.example.shipment.dto.notification.SendShimpentEmailNotificationRequestDto;
import com.example.shipment.exception.NotificationClientException;
import com.example.shipment.exception.NotificationCommunicationException;
import com.example.shipment.exception.NotificationProcessingException;
import com.example.shipment.exception.NotificationRejectedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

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

    public void sendShimpentEmailNotification(
            SendShimpentEmailNotificationRequestDto request) {

        try {
            restClient.post()
                    .uri("/api/notifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();

        } catch (HttpClientErrorException e) {
            throw new NotificationRejectedException(
                    "Notification request rejected", e);

        } catch (HttpServerErrorException e) {
            throw new NotificationProcessingException(
                    "Notification service returned a server error", e);

        } catch (ResourceAccessException e) {
            throw new NotificationCommunicationException(
                    "Communication with notification service failed", e);

        } catch (RestClientException e) {
            throw new NotificationClientException(
                    "Unexpected notification client failure", e);
        }
    }

}