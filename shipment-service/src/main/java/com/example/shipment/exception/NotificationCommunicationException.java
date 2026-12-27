package com.example.shipment.exception;

public class NotificationCommunicationException
        extends RuntimeException {

    public NotificationCommunicationException(
            String message, Throwable cause) {
        super(message, cause);
    }
}