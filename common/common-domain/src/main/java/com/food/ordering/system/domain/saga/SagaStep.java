package com.food.ordering.system.domain.saga;

public interface SagaStep<T> {
    void process(T data);

    void rollback(T data);
}
