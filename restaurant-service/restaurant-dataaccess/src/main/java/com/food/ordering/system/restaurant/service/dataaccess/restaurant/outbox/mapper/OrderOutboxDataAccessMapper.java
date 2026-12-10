package com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.mapper;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.entity.OrderOutboxEntity;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.restaurant.service.domain.outbox.model.OrderOutboxMessage;
import com.food.ordering.system.restaurant.service.domain.outbox.model.RestaurantOrderEventPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class OrderOutboxDataAccessMapper {

    private final ObjectMapper objectMapper;

    public OrderOutboxDataAccessMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public OrderOutboxEntity orderOutboxMessageToOutboxEntity(OrderOutboxMessage orderOutboxMessage) {
        return OrderOutboxEntity.builder()
                .id(orderOutboxMessage.getId())
                .sagaId(orderOutboxMessage.getSagaId())
                .createdAt(orderOutboxMessage.getCreatedAt())
                .type(orderOutboxMessage.getType())
                .payload(createPayload(orderOutboxMessage.getPayload()))
                .outboxStatus(orderOutboxMessage.getOutboxStatus())
                .approvalStatus(orderOutboxMessage.getApprovalStatus())
                .version(orderOutboxMessage.getVersion())
                .build();
    }

    public OrderOutboxMessage orderOutboxEntityToOrderOutboxMessage(OrderOutboxEntity orderOutboxEntity) {
        return OrderOutboxMessage.builder()
                .id(orderOutboxEntity.getId())
                .sagaId(orderOutboxEntity.getSagaId())
                .createdAt(orderOutboxEntity.getCreatedAt())
                .type(orderOutboxEntity.getType())
                .payload(readPayload(orderOutboxEntity.getPayload()))
                .outboxStatus(orderOutboxEntity.getOutboxStatus())
                .approvalStatus(orderOutboxEntity.getApprovalStatus())
                .version(orderOutboxEntity.getVersion())
                .build();
    }

    private String createPayload(RestaurantOrderEventPayload payload) {
        RestaurantOrderEventPayloadJson jsonModel = new RestaurantOrderEventPayloadJson(
                payload.getOrderId().getValue().toString(),
                payload.getRestaurantId().getValue().toString(),
                payload.getCreatedAt(),
                payload.getOrderApprovalStatus().name(),
                payload.getFailureMessages()
        );
        try {
            return objectMapper.writeValueAsString(jsonModel);
        } catch (JsonProcessingException e) {
            log.error("Could not serialize RestaurantOrderEventPayload to JSON!", e);
            throw new OutboxDataAccessException("Could not serialize RestaurantOrderEventPayload to JSON!", e);
        }
    }

    private RestaurantOrderEventPayload readPayload(String payload) {
        try {
            RestaurantOrderEventPayloadJson jsonModel =
                    objectMapper.readValue(payload, RestaurantOrderEventPayloadJson.class);
            return RestaurantOrderEventPayload.builder()
                    .orderId(new OrderId(UUID.fromString(jsonModel.orderId())))
                    .restaurantId(new RestaurantId(UUID.fromString(jsonModel.restaurantId())))
                    .createdAt(jsonModel.createdAt())
                    .orderApprovalStatus(OrderApprovalStatus.valueOf(jsonModel.orderApprovalStatus()))
                    .failureMessages(jsonModel.failureMessages())
                    .build();
        } catch (JsonProcessingException e) {
            log.error("Could not deserialize RestaurantOrderEventPayload from JSON!", e);
            throw new OutboxDataAccessException("Could not deserialize RestaurantOrderEventPayload from JSON!", e);
        }
    }

    private record RestaurantOrderEventPayloadJson(
            @JsonProperty("order_id") String orderId,
            @JsonProperty("restaurant_id") String restaurantId,
            @JsonProperty("created_at") ZonedDateTime createdAt,
            @JsonProperty("order_approval_status") String orderApprovalStatus,
            @JsonProperty("failure_messages") List<String> failureMessages
    ) {
    }
}