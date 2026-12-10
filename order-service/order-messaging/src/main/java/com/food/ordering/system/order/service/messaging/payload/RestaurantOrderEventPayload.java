package com.food.ordering.system.order.service.messaging.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.ZonedDateTime;
import java.util.List;

public record RestaurantOrderEventPayload(
        @JsonProperty("order_id") String orderId,
        @JsonProperty("restaurant_id") String restaurantId,
        @JsonProperty("created_at") ZonedDateTime createdAt,
        @JsonProperty("order_approval_status") String orderApprovalStatus,
        @JsonProperty("failure_messages") List<String> failureMessages
) {
}