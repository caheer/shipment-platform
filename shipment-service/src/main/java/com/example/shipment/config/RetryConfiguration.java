package com.example.shipment.config;

import com.example.shipment.exception.NotificationCommunicationException;
import com.example.shipment.exception.NotificationProcessingException;
import com.example.shipment.exception.NotificationRejectedException;
import com.example.shipment.exception.NotificationTimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.time.Duration;

@Configuration
public class RetryConfiguration {

    @Bean
    public RetryTemplate notificationRetryTemplate(
            @Value("${services.notification.retry.max-retries:2}") int maxRetries,
            @Value("${services.notification.retry.delay:200ms}") Duration delay,
            @Value("${services.notification.retry.multiplier:2.0}") double multiplier,
            @Value("${services.notification.retry.max-delay:2s}") Duration maxDelay,
            @Value("${services.notification.retry.timeout:15s}") Duration timeout) {

        RetryPolicy policy = RetryPolicy.builder()
                .maxRetries(maxRetries)
                .delay(delay)
                .multiplier(multiplier)
                .maxDelay(maxDelay)
                .timeout(timeout) // caps total retry wall-clock time < 30s lease
                .includes(
                        NotificationTimeoutException.class,
                        NotificationCommunicationException.class,
                        NotificationProcessingException.class
                )
                .excludes(NotificationRejectedException.class)
                .build();

        return new RetryTemplate(policy);
    }
}