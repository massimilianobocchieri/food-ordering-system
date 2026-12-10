package com.food.ordering.system.restaurant.service.domain.outbox.model;

import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.ZonedDateTime;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class RestaurantOrderEventPayload {
    private final OrderId orderId;
    private final RestaurantId restaurantId;
    private final ZonedDateTime createdAt;
    private final OrderApprovalStatus orderApprovalStatus;
    private final List<String> failureMessages;
}