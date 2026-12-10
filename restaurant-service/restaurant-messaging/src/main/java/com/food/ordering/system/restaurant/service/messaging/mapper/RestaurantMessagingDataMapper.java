package com.food.ordering.system.restaurant.service.messaging.mapper;


import com.food.ordering.system.domain.valueobject.ProductId;
import com.food.ordering.system.domain.valueobject.RestaurantOrderStatus;
import com.food.ordering.system.restaurant.service.domain.dto.RestaurantApprovalRequest;
import com.food.ordering.system.restaurant.service.domain.entity.Product;
import com.food.ordering.system.restaurant.service.messaging.payload.OrderApprovalEventPayload;
import debezium.order.restaurant_approval_outbox.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class RestaurantMessagingDataMapper {

    public RestaurantApprovalRequest
    restaurantApprovalRequestAvroModelToRestaurantApproval(OrderApprovalEventPayload orderApprovalEventPayload,
                                                           Value restaurantApprovalRequestAvroModel) {
        return RestaurantApprovalRequest.builder()
                .id(restaurantApprovalRequestAvroModel.getId())
                .sagaId(restaurantApprovalRequestAvroModel.getSagaId())
                .restaurantId(orderApprovalEventPayload.restaurantId())
                .orderId(orderApprovalEventPayload.orderId())
                .restaurantOrderStatus(RestaurantOrderStatus.valueOf(orderApprovalEventPayload
                        .restaurantOrderStatus()))
                .products(orderApprovalEventPayload.products()
                        .stream().map(avroModel ->
                                Product.builder()
                                        .productId(new ProductId(UUID.fromString(avroModel.id())))
                                        .quantity(avroModel.quantity())
                                        .build())
                        .collect(Collectors.toList()))
                .price(orderApprovalEventPayload.price())
                .createdAt(Instant.parse(restaurantApprovalRequestAvroModel.getCreatedAt()))
                .build();
    }

}