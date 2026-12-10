package com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.exception;

public class OutboxDataAccessException extends RuntimeException {

    public OutboxDataAccessException(String message) {
        super(message);
    }

    public OutboxDataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}