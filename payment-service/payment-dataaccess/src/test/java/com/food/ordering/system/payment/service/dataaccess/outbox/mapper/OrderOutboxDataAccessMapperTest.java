package com.food.ordering.system.payment.service.dataaccess.outbox.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.payment.service.dataaccess.outbox.entity.OrderOutboxEntity;
import com.food.ordering.system.payment.service.dataaccess.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.payment.service.domain.outbox.model.OrderEventPayload;
import com.food.ordering.system.payment.service.domain.outbox.model.OrderOutboxMessage;
import com.food.ordering.system.payment.service.domain.valueobject.PaymentId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderOutboxDataAccessMapperTest {

    private static final UUID OUTBOX_ID = UUID.randomUUID();
    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final BigDecimal PRICE = new BigDecimal("125.50");
    private static final ZonedDateTime CREATED_AT = ZonedDateTime.now(ZoneOffset.UTC);
    private static final String SAGA_NAME = "OrderProcessingSaga";
    private static final int VERSION = 1;
    private static final String FAILURE_MESSAGE = "Insufficient credit";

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
                () -> assertEquals(PaymentStatus.COMPLETED, entity.getPaymentStatus()),
                () -> assertEquals(OutboxStatus.STARTED, entity.getOutboxStatus()),
                () -> assertEquals(VERSION, entity.getVersion())
        );
        assertSerializedPayload(entity.getPayload());
    }

    @Test
    void shouldDeserializePayloadWhenMappingOutboxEntityToOrderOutboxMessage() {
        String json = """
                {
                  "payment_id": "%s",
                  "customer_id": "%s",
                  "order_id": "%s",
                  "price": %s,
                  "created_at": "%s",
                  "payment_status": "FAILED",
                  "failure_messages": ["%s"]
                }
                """.formatted(PAYMENT_ID, CUSTOMER_ID, ORDER_ID, PRICE, CREATED_AT, FAILURE_MESSAGE);

        OrderOutboxEntity entity = buildOutboxEntity(json, PaymentStatus.FAILED);

        OrderOutboxMessage message = mapper.orderOutboxEntityToOrderPaymentOutboxMessage(entity);

        assertNotNull(message);
        assertAll(
                () -> assertEquals(OUTBOX_ID, message.getId()),
                () -> assertEquals(SAGA_ID, message.getSagaId()),
                () -> assertEquals(CREATED_AT, message.getCreatedAt()),
                () -> assertEquals(SAGA_NAME, message.getType()),
                () -> assertEquals(PaymentStatus.FAILED, message.getPaymentStatus()),
                () -> assertEquals(OutboxStatus.STARTED, message.getOutboxStatus()),
                () -> assertEquals(VERSION, message.getVersion())
        );
        assertDeserializedPayload(message.getPayload());
    }

    @Test
    void shouldThrowOutboxDataAccessExceptionWhenPayloadIsMalformed() {
        OrderOutboxEntity entity = buildOutboxEntity("{not-valid-json}", PaymentStatus.COMPLETED);

        assertThrows(OutboxDataAccessException.class,
                () -> mapper.orderOutboxEntityToOrderPaymentOutboxMessage(entity));
    }

    private OrderOutboxMessage buildOrderOutboxMessage() {
        OrderEventPayload payload = OrderEventPayload.builder()
                .paymentId(new PaymentId(PAYMENT_ID))
                .customerId(new CustomerId(CUSTOMER_ID))
                .orderId(new OrderId(ORDER_ID))
                .price(new Money(PRICE))
                .createdAt(CREATED_AT)
                .paymentStatus(PaymentStatus.COMPLETED)
                .failureMessages(List.of())
                .build();

        return OrderOutboxMessage.builder()
                .id(OUTBOX_ID)
                .sagaId(SAGA_ID)
                .createdAt(CREATED_AT)
                .type(SAGA_NAME)
                .payload(payload)
                .paymentStatus(PaymentStatus.COMPLETED)
                .outboxStatus(OutboxStatus.STARTED)
                .version(1)
                .build();
    }

    private OrderOutboxEntity buildOutboxEntity(String payload, PaymentStatus paymentStatus) {
        return OrderOutboxEntity.builder()
                .id(OUTBOX_ID)
                .sagaId(SAGA_ID)
                .createdAt(CREATED_AT)
                .type(SAGA_NAME)
                .payload(payload)
                .paymentStatus(paymentStatus)
                .outboxStatus(OutboxStatus.STARTED)
                .version(1)
                .build();
    }

    private void assertSerializedPayload(String jsonPayload) throws Exception {
        JsonNode jsonNode = objectMapper.readTree(jsonPayload);

        Set<String> expectedJsonFields = Set.of(
                "payment_id",
                "customer_id",
                "order_id",
                "price",
                "created_at",
                "payment_status",
                "failure_messages"
        );
        Set<String> actualJsonFields = new HashSet<>();
        jsonNode.fieldNames().forEachRemaining(actualJsonFields::add);

        assertAll(
                () -> assertEquals(expectedJsonFields, actualJsonFields),
                () -> assertEquals(PAYMENT_ID.toString(), jsonNode.get("payment_id").asText()),
                () -> assertEquals(CUSTOMER_ID.toString(), jsonNode.get("customer_id").asText()),
                () -> assertEquals(ORDER_ID.toString(), jsonNode.get("order_id").asText()),
                () -> assertEquals(0, PRICE.compareTo(jsonNode.get("price").decimalValue())),
                () -> assertEquals(CREATED_AT, ZonedDateTime.parse(jsonNode.get("created_at").asText())),
                () -> assertEquals(PaymentStatus.COMPLETED.name(), jsonNode.get("payment_status").asText()),
                () -> assertTrue(jsonNode.get("failure_messages").isEmpty())
        );
    }

    private void assertDeserializedPayload(OrderEventPayload payload) {
        assertNotNull(payload);
        assertAll(
                () -> assertEquals(PAYMENT_ID, payload.getPaymentId().getValue()),
                () -> assertEquals(CUSTOMER_ID, payload.getCustomerId().getValue()),
                () -> assertEquals(ORDER_ID, payload.getOrderId().getValue()),
                () -> assertEquals(0, PRICE.compareTo(payload.getPrice().getAmount())),
                () -> assertEquals(CREATED_AT, payload.getCreatedAt()),
                () -> assertEquals(PaymentStatus.FAILED, payload.getPaymentStatus()),
                () -> assertEquals(List.of(FAILURE_MESSAGE), payload.getFailureMessages())
        );
    }
}