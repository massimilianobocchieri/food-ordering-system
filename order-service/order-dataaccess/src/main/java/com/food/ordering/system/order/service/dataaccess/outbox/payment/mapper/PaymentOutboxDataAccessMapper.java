package com.food.ordering.system.order.service.dataaccess.outbox.payment.mapper;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.PaymentOrderStatus;
import com.food.ordering.system.order.service.dataaccess.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.entity.PaymentOutboxEntity;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.UUID;

@Slf4j
@Component
public class PaymentOutboxDataAccessMapper {

    private final ObjectMapper objectMapper;

    public PaymentOutboxDataAccessMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public PaymentOutboxEntity orderPaymentOutboxMessageToOutboxEntity(
            OrderPaymentOutboxMessage orderPaymentOutboxMessage) {
        return PaymentOutboxEntity.builder()
                .id(orderPaymentOutboxMessage.getId())
                .sagaId(orderPaymentOutboxMessage.getSagaId())
                .createdAt(orderPaymentOutboxMessage.getCreatedAt())
                .processedAt(orderPaymentOutboxMessage.getProcessedAt())
                .type(orderPaymentOutboxMessage.getType())
                .payload(createPayload(orderPaymentOutboxMessage.getPayload()))
                .orderStatus(orderPaymentOutboxMessage.getOrderStatus())
                .sagaStatus(orderPaymentOutboxMessage.getSagaStatus())
                .outboxStatus(orderPaymentOutboxMessage.getOutboxStatus())
                .version(orderPaymentOutboxMessage.getVersion())
                .build();
    }

    public OrderPaymentOutboxMessage paymentOutboxEntityToOrderPaymentOutboxMessage(
            PaymentOutboxEntity paymentOutboxEntity) {
        return OrderPaymentOutboxMessage.builder()
                .id(paymentOutboxEntity.getId())
                .sagaId(paymentOutboxEntity.getSagaId())
                .createdAt(paymentOutboxEntity.getCreatedAt())
                .processedAt(paymentOutboxEntity.getProcessedAt())
                .type(paymentOutboxEntity.getType())
                .payload(createOrderPaymentOutboxPayload(paymentOutboxEntity.getPayload()))
                .orderStatus(paymentOutboxEntity.getOrderStatus())
                .sagaStatus(paymentOutboxEntity.getSagaStatus())
                .outboxStatus(paymentOutboxEntity.getOutboxStatus())
                .version(paymentOutboxEntity.getVersion())
                .build();
    }

    // Domain -> Entity (serializzazione)
    private String createPayload(OrderPaymentOutboxPayload payload) {
        try {
            return objectMapper.writeValueAsString(PaymentOutboxEventPayload.fromDomain(payload));
        } catch (JsonProcessingException e) {
            throw new OutboxDataAccessException("Could not create OrderPaymentOutboxPayload object!", e);
        }
    }

    // Entity -> Domain (deserializzazione)
    private OrderPaymentOutboxPayload createOrderPaymentOutboxPayload(String payload) {
        try {
            return objectMapper.readValue(payload, PaymentOutboxEventPayload.class).toDomain();
        } catch (JsonProcessingException e) {
            throw new OutboxDataAccessException("Could not read OrderPaymentOutboxPayload object!", e);
        }
    }

    private record PaymentOutboxEventPayload(
            @JsonProperty("order_id") UUID orderId,
            @JsonProperty("customer_id") UUID customerId,
            @JsonProperty("price") BigDecimal price,
            @JsonProperty("created_at") ZonedDateTime createdAt,
            @JsonProperty("payment_order_status") PaymentOrderStatus paymentOrderStatus
    ) {
        static PaymentOutboxEventPayload fromDomain(OrderPaymentOutboxPayload domain) {
            return new PaymentOutboxEventPayload(
                    domain.orderId().getValue(),
                    domain.customerId().getValue(),
                    domain.price().getAmount(),
                    domain.createdAt(),
                    domain.paymentOrderStatus()
            );
        }

        OrderPaymentOutboxPayload toDomain() {
            return new OrderPaymentOutboxPayload(
                    new OrderId(orderId),
                    new CustomerId(customerId),
                    new Money(price),
                    createdAt,
                    paymentOrderStatus
            );
        }
    }
}