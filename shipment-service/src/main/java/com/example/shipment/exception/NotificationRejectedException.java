package com.example.shipment.exception;

public class NotificationRejectedException
        extends RuntimeException {

    public NotificationRejectedException(
            String message, Throwable cause) {
        super(message, cause);
    }
}