package com.food.ordering.system.order.service.domain.outbox.model.payment;

import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.PaymentOrderStatus;

import java.time.ZonedDateTime;
import java.util.Objects;

public record OrderPaymentOutboxPayload(
        OrderId orderId,
        CustomerId customerId,
        Money price,
        ZonedDateTime createdAt,
        PaymentOrderStatus paymentOrderStatus
) {
    public OrderPaymentOutboxPayload {
        Objects.requireNonNull(orderId, "orderId must not be null");
        Objects.requireNonNull(customerId, "customerId must not be null");
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(paymentOrderStatus, "paymentOrderStatus must not be null");
    }
}