package com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.mapper;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.order.service.dataaccess.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.entity.ApprovalOutboxEntity;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxPayload;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxProduct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class ApprovalOutboxDataAccessMapper {

    private final ObjectMapper objectMapper;

    public ApprovalOutboxDataAccessMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ApprovalOutboxEntity orderApprovalOutboxMessageToOutboxEntity(
            OrderApprovalOutboxMessage orderApprovalOutboxMessage) {
        return ApprovalOutboxEntity.builder()
                .id(orderApprovalOutboxMessage.getId())
                .sagaId(orderApprovalOutboxMessage.getSagaId())
                .createdAt(orderApprovalOutboxMessage.getCreatedAt())
                .processedAt(orderApprovalOutboxMessage.getProcessedAt())
                .type(orderApprovalOutboxMessage.getType())
                .payload(createPayload(orderApprovalOutboxMessage.getPayload()))
                .orderStatus(orderApprovalOutboxMessage.getOrderStatus())
                .sagaStatus(orderApprovalOutboxMessage.getSagaStatus())
                .outboxStatus(orderApprovalOutboxMessage.getOutboxStatus())
                .version(orderApprovalOutboxMessage.getVersion())
                .build();
    }

    public OrderApprovalOutboxMessage approvalOutboxEntityToOrderApprovalOutboxMessage(
            ApprovalOutboxEntity approvalOutboxEntity) {
        return OrderApprovalOutboxMessage.builder()
                .id(approvalOutboxEntity.getId())
                .sagaId(approvalOutboxEntity.getSagaId())
                .createdAt(approvalOutboxEntity.getCreatedAt())
                .processedAt(approvalOutboxEntity.getProcessedAt())
                .type(approvalOutboxEntity.getType())
                .payload(createOrderApprovalOutboxPayload(approvalOutboxEntity.getPayload(), approvalOutboxEntity.getId()))
                .orderStatus(approvalOutboxEntity.getOrderStatus())
                .sagaStatus(approvalOutboxEntity.getSagaStatus())
                .outboxStatus(approvalOutboxEntity.getOutboxStatus())
                .version(approvalOutboxEntity.getVersion())
                .build();
    }

    private String createPayload(OrderApprovalOutboxPayload payload) {
        try {
            return objectMapper.writeValueAsString(ApprovalOutboxEventPayload.fromDomain(payload));
        } catch (JsonProcessingException e) {
            log.error("Could not serialize OrderApprovalOutboxPayload for order id: {}",
                    payload.orderId().getValue(), e);
            throw new OutboxDataAccessException("Could not serialize OrderApprovalOutboxPayload for order id: " +
                    payload.orderId().getValue(), e);
        }
    }

    private OrderApprovalOutboxPayload createOrderApprovalOutboxPayload(String rawPayload, UUID outboxId) {
        try {
            return objectMapper.readValue(rawPayload, ApprovalOutboxEventPayload.class).toDomain();
        } catch (JsonProcessingException e) {
            log.error("Could not deserialize OrderApprovalEventPayload for outbox id: {}", outboxId, e);
            throw new OutboxDataAccessException("Could not deserialize OrderApprovalEventPayload for outbox id: " +
                    outboxId, e);
        }
    }

    private record ApprovalOutboxEventPayload(
            @JsonProperty("order_id") UUID orderId,
            @JsonProperty("restaurant_id") UUID restaurantId,
            @JsonProperty("price") BigDecimal price,
            @JsonProperty("created_at") ZonedDateTime createdAt,
            @JsonProperty("restaurant_order_status") String restaurantOrderStatus,
            @JsonProperty("products") List<ApprovalOutboxEventProduct> products
    ) {
        static ApprovalOutboxEventPayload fromDomain(OrderApprovalOutboxPayload domain) {
            List<ApprovalOutboxEventProduct> eventProducts = domain.products() == null
                    ? List.of()
                    : domain.products().stream()
                    .map(ApprovalOutboxEventProduct::fromDomain)
                    .toList();

            return new ApprovalOutboxEventPayload(
                    domain.orderId().getValue(),
                    domain.restaurantId().getValue(),
                    domain.price().getAmount(),
                    domain.createdAt(),
                    domain.restaurantOrderStatus().name(),
                    eventProducts
            );
        }

        OrderApprovalOutboxPayload toDomain() {
            List<OrderApprovalOutboxProduct> domainProducts = products == null
                    ? List.of()
                    : products.stream()
                    .map(ApprovalOutboxEventProduct::toDomain)
                    .toList();

            return new OrderApprovalOutboxPayload(
                    new OrderId(orderId),
                    new RestaurantId(restaurantId),
                    new Money(price),
                    createdAt,
                    RestaurantOrderStatus.valueOf(restaurantOrderStatus),
                    domainProducts
            );
        }
    }

    private record ApprovalOutboxEventProduct(
            @JsonProperty("id") UUID id,
            @JsonProperty("quantity") int quantity
    ) {
        static ApprovalOutboxEventProduct fromDomain(OrderApprovalOutboxProduct domain) {
            return new ApprovalOutboxEventProduct(
                    domain.productId().getValue(),
                    domain.quantity()
            );
        }

        OrderApprovalOutboxProduct toDomain() {
            return new OrderApprovalOutboxProduct(
                    new ProductId(id),
                    quantity
            );
        }
    }
}