package com.food.ordering.system.domain.outbox;

public interface OutboxScheduler {

    void processOutboxMessage();
}
