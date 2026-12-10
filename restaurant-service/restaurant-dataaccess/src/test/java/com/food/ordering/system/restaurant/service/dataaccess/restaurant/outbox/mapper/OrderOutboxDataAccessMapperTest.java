package com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import com.food.ordering.system.outbox.OutboxStatus;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.entity.OrderOutboxEntity;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.restaurant.service.domain.outbox.model.OrderOutboxMessage;
import com.food.ordering.system.restaurant.service.domain.outbox.model.RestaurantOrderEventPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderOutboxDataAccessMapperTest {

    private static final UUID OUTBOX_ID = UUID.randomUUID();
    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final ZonedDateTime CREATED_AT = ZonedDateTime.now(ZoneOffset.UTC);
    private static final String SAGA_NAME = "OrderProcessingSaga";
    private static final int VERSION = 1;
    private static final String FAILURE_MESSAGE = "Product is out of stock";

    private ObjectMapper objectMapper;
    private OrderOutboxDataAccessMapper mapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper = new OrderOutboxDataAccessMapper(objectMapper);
    }

    @Test
    void shouldSerializePayloadWhenMappingOrderOutboxMessageToOutboxEntity() throws Exception {
        OrderOutboxMessage message = buildOrderOutboxMessage();

        OrderOutboxEntity entity = mapper.orderOutboxMessageToOutboxEntity(message);

        assertNotNull(entity);
        assertAll(
                () -> assertEquals(OUTBOX_ID, entity.getId()),
                () -> assertEquals(SAGA_ID, entity.getSagaId()),
                () -> assertEquals(CREATED_AT, entity.getCreatedAt()),
                () -> assertEquals(SAGA_NAME, entity.getType()),
                () -> assertEquals(OrderApprovalStatus.APPROVED, entity.getApprovalStatus()),
                () -> assertEquals(OutboxStatus.STARTED, entity.getOutboxStatus()),
                () -> assertEquals(VERSION, entity.getVersion())
        );
        assertSerializedPayload(entity.getPayload());
    }

    @Test
    void shouldDeserializePayloadWhenMappingOutboxEntityToOrderOutboxMessage() {
        String json = """
                {
                  "order_id": "%s",
                  "restaurant_id": "%s",
                  "created_at": "%s",
                  "order_approval_status": "REJECTED",
                  "failure_messages": ["%s"]
                }
                """.formatted(ORDER_ID, RESTAURANT_ID, CREATED_AT, FAILURE_MESSAGE);

        OrderOutboxEntity entity = buildOutboxEntity(json, OrderApprovalStatus.REJECTED);

        OrderOutboxMessage message = mapper.orderOutboxEntityToOrderOutboxMessage(entity);

        assertNotNull(message);
        assertAll(
                () -> assertEquals(OUTBOX_ID, message.getId()),
                () -> assertEquals(SAGA_ID, message.getSagaId()),
                () -> assertEquals(CREATED_AT, message.getCreatedAt()),
                () -> assertEquals(SAGA_NAME, message.getType()),
                () -> assertEquals(OrderApprovalStatus.REJECTED, message.getApprovalStatus()),
                () -> assertEquals(OutboxStatus.STARTED, message.getOutboxStatus()),
                () -> assertEquals(VERSION, message.getVersion())
        );
        assertDeserializedPayload(message.getPayload());
    }

    @Test
    void shouldThrowOutboxDataAccessExceptionWhenPayloadIsMalformed() {
        OrderOutboxEntity entity = buildOutboxEntity("{not-valid-json}", OrderApprovalStatus.APPROVED);

        assertThrows(OutboxDataAccessException.class,
                () -> mapper.orderOutboxEntityToOrderOutboxMessage(entity));
    }

    private OrderOutboxMessage buildOrderOutboxMessage() {
        RestaurantOrderEventPayload payload = RestaurantOrderEventPayload.builder()
                .orderId(new OrderId(ORDER_ID))
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .createdAt(CREATED_AT)
                .orderApprovalStatus(OrderApprovalStatus.APPROVED)
                .failureMessages(List.of())
                .build();

        return OrderOutboxMessage.builder()
                .id(OUTBOX_ID)
                .sagaId(SAGA_ID)
                .createdAt(CREATED_AT)
                .type(SAGA_NAME)
                .payload(payload)
                .approvalStatus(OrderApprovalStatus.APPROVED)
                .outboxStatus(OutboxStatus.STARTED)
                .version(VERSION)
                .build();
    }

    private OrderOutboxEntity buildOutboxEntity(String payload, OrderApprovalStatus approvalStatus) {
        return OrderOutboxEntity.builder()
                .id(OUTBOX_ID)
                .sagaId(SAGA_ID)
                .createdAt(CREATED_AT)
                .type(SAGA_NAME)
                .payload(payload)
                .approvalStatus(approvalStatus)
                .outboxStatus(OutboxStatus.STARTED)
                .version(VERSION)
                .build();
    }

    private void assertSerializedPayload(String jsonPayload) throws Exception {
        JsonNode jsonNode = objectMapper.readTree(jsonPayload);

        Set<String> expectedJsonFields = Set.of(
                "order_id",
                "restaurant_id",
                "created_at",
                "order_approval_status",
                "failure_messages"
        );
        Set<String> actualJsonFields = new HashSet<>();
        jsonNode.fieldNames().forEachRemaining(actualJsonFields::add);

        assertAll(
                () -> assertEquals(expectedJsonFields, actualJsonFields),
                () -> assertEquals(ORDER_ID.toString(), jsonNode.get("order_id").asText()),
                () -> assertEquals(RESTAURANT_ID.toString(), jsonNode.get("restaurant_id").asText()),
                () -> assertEquals(CREATED_AT, ZonedDateTime.parse(jsonNode.get("created_at").asText())),
                () -> assertEquals(OrderApprovalStatus.APPROVED.name(), jsonNode.get("order_approval_status").asText()),
                () -> assertTrue(jsonNode.get("failure_messages").isEmpty())
        );
    }

    private void assertDeserializedPayload(RestaurantOrderEventPayload payload) {
        assertNotNull(payload);
        assertAll(
                () -> assertEquals(ORDER_ID, payload.getOrderId().getValue()),
                () -> assertEquals(RESTAURANT_ID, payload.getRestaurantId().getValue()),
                () -> assertEquals(CREATED_AT, payload.getCreatedAt()),
                () -> assertEquals(OrderApprovalStatus.REJECTED, payload.getOrderApprovalStatus()),
                () -> assertEquals(List.of(FAILURE_MESSAGE), payload.getFailureMessages())
        );
    }
}