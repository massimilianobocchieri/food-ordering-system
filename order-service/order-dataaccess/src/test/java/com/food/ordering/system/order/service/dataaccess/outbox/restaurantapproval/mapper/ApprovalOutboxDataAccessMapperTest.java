package com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.order.service.dataaccess.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.entity.ApprovalOutboxEntity;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxPayload;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxProduct;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ApprovalOutboxDataAccessMapperTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final int QUANTITY = 2;
    private static final SagaStatus SAGA_STATUS = SagaStatus.STARTED;
    private static final OutboxStatus OUTBOX_STATUS = OutboxStatus.STARTED;
    private static final OrderStatus ORDER_STATUS = OrderStatus.PAID;
    private static final String UTC = "UTC";
    private static final ZonedDateTime CREATED_AT = ZonedDateTime.now(ZoneId.of(UTC));
    private static final ZonedDateTime PROCESSED_AT = ZonedDateTime.now(ZoneId.of(UTC));
    private static final int VERSION = 0;
    private static final String SAGA_TYPE = "SAGA_TYPE";
    private static final BigDecimal PRICE = BigDecimal.TEN;
    private static final RestaurantOrderStatus RESTAURANT_ORDER_STATUS = RestaurantOrderStatus.PAID;

    private ObjectMapper objectMapper;
    private ApprovalOutboxDataAccessMapper mapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        mapper = new ApprovalOutboxDataAccessMapper(objectMapper);
    }

    @Test
    void shouldMapApprovalOutboxToApprovalOutboxEntity() {
        OrderApprovalOutboxMessage outboxMessage = buildApprovalOutboxMessage();

        ApprovalOutboxEntity outboxEntity = mapper.orderApprovalOutboxMessageToOutboxEntity(outboxMessage);

        assertAll("ApprovalOutboxEntity mapping",
                () -> assertEquals(ID, outboxEntity.getId()),
                () -> assertEquals(SAGA_ID, outboxEntity.getSagaId()),
                () -> assertEquals(CREATED_AT, outboxEntity.getCreatedAt()),
                () -> assertEquals(PROCESSED_AT, outboxEntity.getProcessedAt()),
                () -> assertEquals(SAGA_STATUS, outboxEntity.getSagaStatus()),
                () -> assertEquals(ORDER_STATUS, outboxEntity.getOrderStatus()),
                () -> assertEquals(OUTBOX_STATUS, outboxEntity.getOutboxStatus()),
                () -> assertEquals(SAGA_TYPE, outboxEntity.getType()),
                () -> assertEquals(VERSION, outboxEntity.getVersion())
        );
        assertPayloadJson(outboxEntity.getPayload());
    }

    @Test
    void shouldPreserveAllFieldsOnRoundTrip() {
        OrderApprovalOutboxMessage original = buildApprovalOutboxMessage();
        ApprovalOutboxEntity entity = mapper.orderApprovalOutboxMessageToOutboxEntity(original);
        entity.setProcessedAt(PROCESSED_AT);

        OrderApprovalOutboxMessage reconstructed = mapper.approvalOutboxEntityToOrderApprovalOutboxMessage(entity);

        assertAll("Round-trip OrderApprovalOutboxMessage",
                () -> assertEquals(original.getId(), reconstructed.getId()),
                () -> assertEquals(original.getSagaId(), reconstructed.getSagaId()),
                () -> assertEquals(original.getCreatedAt(), reconstructed.getCreatedAt()),
                () -> assertEquals(original.getProcessedAt(), reconstructed.getProcessedAt()),
                () -> assertEquals(original.getType(), reconstructed.getType()),
                () -> assertEquals(original.getSagaStatus(), reconstructed.getSagaStatus()),
                () -> assertEquals(original.getOrderStatus(), reconstructed.getOrderStatus()),
                () -> assertEquals(original.getOutboxStatus(), reconstructed.getOutboxStatus()),
                () -> assertEquals(original.getVersion(), reconstructed.getVersion()),
                () -> assertEquals(original.getPayload().orderId(), reconstructed.getPayload().orderId()),
                () -> assertEquals(original.getPayload().restaurantId(), reconstructed.getPayload().restaurantId()),
                () -> assertEquals(0, original.getPayload().price().getAmount()
                        .compareTo(reconstructed.getPayload().price().getAmount())),
                () -> assertEquals(original.getPayload().createdAt().toInstant(),
                        reconstructed.getPayload().createdAt().toInstant()),
                () -> assertEquals(original.getPayload().restaurantOrderStatus(),
                        reconstructed.getPayload().restaurantOrderStatus()),
                () -> assertEquals(original.getPayload().products(), reconstructed.getPayload().products())
        );
    }

    @Test
    void shouldThrowOutboxDataAccessExceptionWhenPayloadIsInvalidJson() {
        ApprovalOutboxEntity corruptedEntity = ApprovalOutboxEntity.builder()
                .id(ID)
                .payload("{ invalid-json")
                .build();

        OutboxDataAccessException exception = assertThrows(
                OutboxDataAccessException.class,
                () -> mapper.approvalOutboxEntityToOrderApprovalOutboxMessage(corruptedEntity)
        );

        assertAll("OutboxDataAccessException contract",
                () -> assertTrue(exception.getMessage().contains(ID.toString())),
                () -> assertInstanceOf(JsonProcessingException.class, exception.getCause())
        );
    }

    private static OrderApprovalOutboxMessage buildApprovalOutboxMessage() {
        return OrderApprovalOutboxMessage.builder()
                .id(ID)
                .sagaId(SAGA_ID)
                .orderStatus(ORDER_STATUS)
                .sagaStatus(SAGA_STATUS)
                .outboxStatus(OUTBOX_STATUS)
                .createdAt(CREATED_AT)
                .processedAt(PROCESSED_AT)
                .type(SAGA_TYPE)
                .payload(new OrderApprovalOutboxPayload(
                        new OrderId(ORDER_ID),
                        new RestaurantId(RESTAURANT_ID),
                        new Money(PRICE),
                        CREATED_AT,
                        RESTAURANT_ORDER_STATUS,
                        List.of(new OrderApprovalOutboxProduct(new ProductId(PRODUCT_ID), QUANTITY))
                ))
                .version(VERSION)
                .build();
    }

    private void assertPayloadJson(String payload) {
        JsonNode jsonNode = assertDoesNotThrow(() -> objectMapper.readTree(payload));

        Set<String> expectedFields = Set.of(
                "order_id",
                "restaurant_id",
                "price",
                "created_at",
                "restaurant_order_status",
                "products"
        );
        Set<String> actualFields = new HashSet<>();
        jsonNode.fieldNames().forEachRemaining(actualFields::add);

        JsonNode productsNode = jsonNode.get("products");
        JsonNode firstProductNode = productsNode.get(0);
        Set<String> expectedProductFields = Set.of("id", "quantity");
        Set<String> actualProductFields = new HashSet<>();
        firstProductNode.fieldNames().forEachRemaining(actualProductFields::add);

        assertAll("Payload JSON contract",
                () -> assertEquals(expectedFields, actualFields),
                () -> assertEquals(ORDER_ID.toString(), jsonNode.get("order_id").asText()),
                () -> assertEquals(RESTAURANT_ID.toString(), jsonNode.get("restaurant_id").asText()),
                () -> assertEquals(0, PRICE.compareTo(jsonNode.get("price").decimalValue())),
                () -> assertEquals(CREATED_AT.toInstant(), ZonedDateTime.parse(jsonNode.get("created_at").asText()).toInstant()),
                () -> assertEquals(RESTAURANT_ORDER_STATUS.name(), jsonNode.get("restaurant_order_status").asText()),
                () -> assertTrue(productsNode.isArray()),
                () -> assertEquals(1, productsNode.size()),
                () -> assertEquals(expectedProductFields, actualProductFields),
                () -> assertEquals(PRODUCT_ID.toString(), firstProductNode.get("id").asText()),
                () -> assertEquals(QUANTITY, firstProductNode.get("quantity").asInt())
        );
    }
}