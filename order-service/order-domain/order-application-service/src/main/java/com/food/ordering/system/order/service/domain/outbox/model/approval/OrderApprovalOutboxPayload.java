package com.food.ordering.system.order.service.domain.outbox.model.approval;

import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import com.food.ordering.system.domain.valueobject.RestaurantOrderStatus;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;

public record OrderApprovalOutboxPayload(
        OrderId orderId,
        RestaurantId restaurantId,
        Money price,
        ZonedDateTime createdAt,
        RestaurantOrderStatus restaurantOrderStatus,
        List<OrderApprovalOutboxProduct> products
) {
    public OrderApprovalOutboxPayload {
        Objects.requireNonNull(orderId, "orderId must not be null");
        Objects.requireNonNull(restaurantId, "restaurantId must not be null");
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(restaurantOrderStatus, "restaurantOrderStatus must not be null");
        products = List.copyOf(Objects.requireNonNull(products, "products must not be null"));
    }
}