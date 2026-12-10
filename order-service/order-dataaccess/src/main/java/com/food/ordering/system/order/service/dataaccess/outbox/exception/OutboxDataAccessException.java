package com.food.ordering.system.order.service.dataaccess.outbox.exception;

public class OutboxDataAccessException extends RuntimeException {
    public OutboxDataAccessException(String message) {
        super(message);
    }

    public OutboxDataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
