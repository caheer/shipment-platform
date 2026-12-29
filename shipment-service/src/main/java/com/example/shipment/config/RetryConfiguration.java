package com.example.shipment.config;

import com.example.shipment.exception.NotificationCommunicationException;
import com.example.shipment.exception.NotificationProcessingException;
import com.example.shipment.exception.NotificationTimeoutException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.time.Duration;

@Configuration
public class RetryConfiguration {

    @Bean
    public RetryTemplate notificationRetryTemplate() {

        RetryPolicy policy = RetryPolicy.builder()
                .maxRetries(2)
                .delay(Duration.ofMillis(200))
                .multiplier(2.0)
                .maxDelay(Duration.ofSeconds(2))
                .includes(
                        NotificationTimeoutException.class,
                        NotificationCommunicationException.class,
                        NotificationProcessingException.class
                )
                .build();

        return new RetryTemplate(policy);
    }
}