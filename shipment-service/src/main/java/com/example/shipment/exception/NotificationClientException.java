package com.example.shipment.exception;

public class NotificationClientException
        extends RuntimeException {

    public NotificationClientException(
            String message, Throwable cause) {
        super(message, cause);
    }
}