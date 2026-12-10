package com.food.ordering.system.payment.service.messaging.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.ZonedDateTime;

public record OrderPaymentEventPayload(
        @JsonProperty("id") String id,
        @JsonProperty("saga_id") String sagaId,
        @JsonProperty("order_id") String orderId,
        @JsonProperty("customer_id") String customerId,
        @JsonProperty("price") BigDecimal price,
        @JsonProperty("created_at") ZonedDateTime createdAt,
        @JsonProperty("payment_order_status") String paymentOrderStatus
) {
}