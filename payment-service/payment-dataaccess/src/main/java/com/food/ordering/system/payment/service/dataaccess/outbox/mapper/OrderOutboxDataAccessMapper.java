package com.food.ordering.system.payment.service.dataaccess.outbox.mapper;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.payment.service.dataaccess.outbox.entity.OrderOutboxEntity;
import com.food.ordering.system.payment.service.dataaccess.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.payment.service.domain.outbox.model.OrderEventPayload;
import com.food.ordering.system.payment.service.domain.outbox.model.OrderOutboxMessage;
import com.food.ordering.system.payment.service.domain.valueobject.PaymentId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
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
                .paymentStatus(orderOutboxMessage.getPaymentStatus())
                .version(orderOutboxMessage.getVersion())
                .build();
    }

    public OrderOutboxMessage orderOutboxEntityToOrderPaymentOutboxMessage(OrderOutboxEntity orderOutboxEntity) {
        return OrderOutboxMessage.builder()
                .id(orderOutboxEntity.getId())
                .sagaId(orderOutboxEntity.getSagaId())
                .createdAt(orderOutboxEntity.getCreatedAt())
                .type(orderOutboxEntity.getType())
                .payload(getOrderEventPayload(orderOutboxEntity.getPayload()))
                .outboxStatus(orderOutboxEntity.getOutboxStatus())
                .paymentStatus(orderOutboxEntity.getPaymentStatus())
                .version(orderOutboxEntity.getVersion())
                .build();
    }

    private String createPayload(OrderEventPayload payload) {
        try {
            OrderEventPayloadJson jsonPayload = new OrderEventPayloadJson(
                    payload.getPaymentId().getValue().toString(),
                    payload.getCustomerId().getValue().toString(),
                    payload.getOrderId().getValue().toString(),
                    payload.getPrice().getAmount(),
                    payload.getCreatedAt(),
                    payload.getPaymentStatus().name(),
                    payload.getFailureMessages()
            );
            return objectMapper.writeValueAsString(jsonPayload);
        } catch (JsonProcessingException e) {
            log.error("Could not create OrderEventPayload json!", e);
            throw new OutboxDataAccessException("Could not create OrderEventPayload json!", e);
        }
    }

    private OrderEventPayload getOrderEventPayload(String payload) {
        try {
            OrderEventPayloadJson jsonPayload = objectMapper.readValue(payload, OrderEventPayloadJson.class);
            return OrderEventPayload.builder()
                    .paymentId(new PaymentId(UUID.fromString(jsonPayload.paymentId())))
                    .customerId(new CustomerId(UUID.fromString(jsonPayload.customerId())))
                    .orderId(new OrderId(UUID.fromString(jsonPayload.orderId())))
                    .price(new Money(jsonPayload.price()))
                    .createdAt(jsonPayload.createdAt())
                    .paymentStatus(PaymentStatus.valueOf(jsonPayload.paymentStatus()))
                    .failureMessages(jsonPayload.failureMessages())
                    .build();
        } catch (JsonProcessingException e) {
            log.error("Could not read OrderEventPayload json!", e);
            throw new OutboxDataAccessException("Could not read OrderEventPayload json!", e);
        }
    }

    private record OrderEventPayloadJson(
            @JsonProperty("payment_id") String paymentId,
            @JsonProperty("customer_id") String customerId,
            @JsonProperty("order_id") String orderId,
            @JsonProperty("price") BigDecimal price,
            @JsonProperty("created_at") ZonedDateTime createdAt,
            @JsonProperty("payment_status") String paymentStatus,
            @JsonProperty("failure_messages") List<String> failureMessages
    ) {
    }
}