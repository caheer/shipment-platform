package com.example.shipment.exception;

public class NotificationTimeoutException
        extends RuntimeException {

    public NotificationTimeoutException(
            String message, Throwable cause) {
        super(message, cause);
    }
}