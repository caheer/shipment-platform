package com.example.shipment.client;


import com.example.shipment.config.RetryConfiguration;
import com.example.shipment.dto.notification.SendShipmentEmailNotificationRequestDto;
import com.example.shipment.exception.NotificationCommunicationException;
import com.example.shipment.exception.NotificationProcessingException;
import com.example.shipment.exception.NotificationRejectedException;
import com.example.shipment.exception.NotificationTimeoutException;
import com.example.shipment.model.ShipmentStatus;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class NotificationRestClientTest {

    private HttpServer server;
    private String baseUrl;
    private RetryTemplate retryTemplate;
    private NotificationRestClient client;
    private CircuitBreaker circuitBreaker;

    private final AtomicInteger requestCount = new AtomicInteger();
    private final List<String> seenIdempotencyKeys = Collections.synchronizedList(new ArrayList<>());
    private volatile int responseStatus = 204;
    private volatile long responseDelayMs = 0;
    private volatile int failFirstNTimesWith503 = 0;

    @BeforeEach
    void setUp() throws IOException {
        circuitBreaker = CircuitBreaker.ofDefaults("notificationService");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/notifications", exchange -> {
            int attempt = requestCount.incrementAndGet();
            String key = exchange.getRequestHeaders().getFirst("Idempotency-Key");
            seenIdempotencyKeys.add(key);

            // Drain request body so keep-alive / connection handling stays clean
            byte[] body = exchange.getRequestBody().readAllBytes();

            if (responseDelayMs > 0) {
                try {
                    Thread.sleep(responseDelayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }

            int statusToReturn = (attempt <= failFirstNTimesWith503) ? 503 : responseStatus;
            exchange.sendResponseHeaders(statusToReturn, -1);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(new byte[0]);
            }
            if (body.length < 0) {
                throw new AssertionError("unreachable");
            }
        });
        server.start();

        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        retryTemplate = new RetryConfiguration().notificationRetryTemplate(
                2,
                Duration.ofMillis(200),
                2.0,
                Duration.ofSeconds(2),
                Duration.ofSeconds(15)
        );

        client = new NotificationRestClient(
                RestClient.builder(),
                retryTemplate,
                circuitBreaker,
                baseUrl,
                Duration.ofSeconds(1),
                Duration.ofMillis(200)
        );
        //responseDelayMs = 450; // > 200ms readTimeout, fast enough for 3 attempts + backoff

    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void sendsNotificationWithIdempotencyKeyOn204() {
        responseStatus = 204;
        UUID key = UUID.randomUUID();
        SendShipmentEmailNotificationRequestDto request = sampleRequest();

        assertDoesNotThrow(() -> client.sendShipmentEmailNotification(request, key));

        assertEquals(1, requestCount.get());
        assertEquals(List.of(key.toString()), seenIdempotencyKeys);
    }

    @Test
    void retries503AndSucceedsWithinMaxAttempts() {
        failFirstNTimesWith503 = 2; // 1st & 2nd fail -> 3rd succeeds (matches maxRetries(2))
        responseStatus = 204;
        UUID key = UUID.randomUUID();

        assertDoesNotThrow(() -> client.sendShipmentEmailNotification(sampleRequest(), key));

        assertEquals(3, requestCount.get());
        assertTrue(seenIdempotencyKeys.stream().allMatch(key.toString()::equals));
    }

    @Test
    void doesNotRetry400ClientError() {
        responseStatus = 400;
        UUID key = UUID.randomUUID();

        assertThrows(NotificationRejectedException.class,
                () -> client.sendShipmentEmailNotification(sampleRequest(), key));

        assertEquals(1, requestCount.get());
    }

    @Test
    void retries409ConflictUpToMaxAttempts() {
        responseStatus = 409;
        UUID key = UUID.randomUUID();

        assertThrows(NotificationProcessingException.class,
                () -> client.sendShipmentEmailNotification(sampleRequest(), key));

        assertEquals(3, requestCount.get());
    }

    @Test
    void retriesSocketTimeoutAndThrowsNotificationTimeoutException() {

        responseDelayMs = 450; // > 400ms readTimeout
        UUID key = UUID.randomUUID();

        assertThrows(NotificationTimeoutException.class,
                () -> client.sendShipmentEmailNotification(sampleRequest(), key));

        assertEquals(3, requestCount.get());

        assertTrue(requestCount.get() >= 2 && requestCount.get() <= 3,
                "Expected 2 or 3 attempts depending on timeout budget, got " + requestCount.get());

    }

    @Test
    void retriesConnectionRefusedWhenServerStopped() {
        server.stop(0);
        RetryClientFixture stoppedClient = new RetryClientFixture(baseUrl, retryTemplate);

        assertThrows(NotificationCommunicationException.class,
                () -> stoppedClient.client.sendShipmentEmailNotification(sampleRequest(), UUID.randomUUID()));
    }

    private SendShipmentEmailNotificationRequestDto sampleRequest() {
        // Adjust constructor/fields to match your DTO definition
        return new SendShipmentEmailNotificationRequestDto(
                UUID.randomUUID(),
                "Order #1001",
                ShipmentStatus.PICKED_UP, // adjust to your enum constant
                "Standard parcel"
        );
    }

    private record RetryClientFixture(NotificationRestClient client) {
        RetryClientFixture(String baseUrl, RetryTemplate retryTemplate) {
            this(new NotificationRestClient(
                    RestClient.builder(),
                    retryTemplate,
                    CircuitBreaker.ofDefaults("notificationService"),
                    baseUrl,
                    Duration.ofMillis(200),
                    Duration.ofMillis(200)
            ));
        }
    }
}
