package com.food.ordering.system.restaurant.service.messaging.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

public record OrderApprovalEventPayload(
        @JsonProperty("order_id") String orderId,
        @JsonProperty("restaurant_id") String restaurantId,
        @JsonProperty("price") BigDecimal price,
        @JsonProperty("created_at") ZonedDateTime createdAt,
        @JsonProperty("restaurant_order_status") String restaurantOrderStatus,
        @JsonProperty("products") List<OrderApprovalEventProduct> products
) {
    public record OrderApprovalEventProduct(
            @JsonProperty("id") String id,
            @JsonProperty("quantity") Integer quantity
    ) {
    }
}