package com.example.shipment.client;

import com.example.shipment.dto.notification.SendShipmentEmailNotificationRequestDto;
import com.example.shipment.exception.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.UUID;

@Component
public class NotificationRestClient {

    private final RestClient restClient;

    private final RetryTemplate retryTemplate;

    public NotificationRestClient(
            RestClient.Builder builder,
            RetryTemplate retryTemplate,
            @Value("${services.notification.base-url}") String baseUrl,
            @Value("${services.notification.connect-timeout}") Duration connectTimeout,
            @Value("${services.notification.read-timeout}") Duration readTimeout) {
        this.retryTemplate = retryTemplate;

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);

        this.restClient = builder
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public void sendShipmentEmailNotification(
            SendShipmentEmailNotificationRequestDto request,
            UUID idempotencyKey) {

        retryTemplate.invoke(() ->
                sendNotificationRequest(request, idempotencyKey));
    }

    private void sendNotificationRequest(
            SendShipmentEmailNotificationRequestDto request,
            UUID idempotencyKey) {

        try {
            restClient.post()
                    .uri("/api/notifications")
                    .header("Idempotency-Key", idempotencyKey.toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();

        } catch (HttpClientErrorException.Conflict | HttpClientErrorException.TooManyRequests e) {
            throw new NotificationProcessingException("Notification service busy or rate-limited", e);
        } catch (HttpClientErrorException e) {
            throw new NotificationRejectedException("Notification request rejected", e);
        } catch (HttpServerErrorException e) {
            throw new NotificationProcessingException("Notification service returned a server error", e);
        } catch (ResourceAccessException e) {
            if (hasCause(e, SocketTimeoutException.class)) {
                throw new NotificationTimeoutException("Notification service timed out", e);
            }
            throw new NotificationCommunicationException("Communication with notification service failed", e);
        }
    }

    private static boolean hasCause(Throwable root, Class<? extends Throwable> target) {
        Throwable current = root;
        int depth = 0;
        while (current != null && depth++ < 16) {
            if (target.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

}