package com.food.ordering.system.order.service.messaging.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

public record PaymentOrderEventPayload(
        @JsonProperty("payment_id") String paymentId,
        @JsonProperty("customer_id") String customerId,
        @JsonProperty("order_id") String orderId,
        @JsonProperty("price") BigDecimal price,
        @JsonProperty("created_at") ZonedDateTime createdAt,
        @JsonProperty("payment_status") String paymentStatus,
        @JsonProperty("failure_messages") List<String> failureMessages
) {
}