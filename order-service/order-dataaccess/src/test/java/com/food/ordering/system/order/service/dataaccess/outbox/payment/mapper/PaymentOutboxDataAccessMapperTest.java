package com.food.ordering.system.order.service.dataaccess.outbox.payment.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.order.service.dataaccess.outbox.exception.OutboxDataAccessException;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.entity.PaymentOutboxEntity;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaymentOutboxDataAccessMapperTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final SagaStatus SAGA_STATUS = SagaStatus.STARTED;
    private static final OutboxStatus OUTBOX_STATUS = OutboxStatus.STARTED;
    private static final OrderStatus ORDER_STATUS = OrderStatus.PAID;
    private static final String UTC = "UTC";
    private static final ZonedDateTime CREATED_AT = ZonedDateTime.now(ZoneId.of(UTC));
    private static final ZonedDateTime PROCESSED_AT = ZonedDateTime.now(ZoneId.of(UTC));
    private static final int VERSION = 0;
    private static final String SAGA_TYPE = "SAGA_TYPE";
    private static final BigDecimal PRICE = BigDecimal.ONE;
    private static final PaymentOrderStatus PAYMENT_ORDER_STATUS = PaymentOrderStatus.PENDING;

    private ObjectMapper objectMapper;
    private PaymentOutboxDataAccessMapper mapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        mapper = new PaymentOutboxDataAccessMapper(objectMapper);
    }

    @Test
    void shouldMapPaymentOutboxToPaymentOutboxEntity() {
        OrderPaymentOutboxMessage outboxMessage = buildPaymentOutboxMessage();

        PaymentOutboxEntity outboxEntity = mapper.orderPaymentOutboxMessageToOutboxEntity(outboxMessage);

        assertAll("PaymentOutboxEntity mapping",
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
        OrderPaymentOutboxMessage original = buildPaymentOutboxMessage();
        PaymentOutboxEntity entity = mapper.orderPaymentOutboxMessageToOutboxEntity(original);
        entity.setProcessedAt(PROCESSED_AT);

        OrderPaymentOutboxMessage reconstructed = mapper.paymentOutboxEntityToOrderPaymentOutboxMessage(entity);

        assertAll("Round-trip OrderPaymentOutboxMessage",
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
                () -> assertEquals(original.getPayload().customerId(), reconstructed.getPayload().customerId()),
                () -> assertEquals(0, original.getPayload().price().getAmount()
                        .compareTo(reconstructed.getPayload().price().getAmount())),
                () -> assertEquals(original.getPayload().createdAt().toInstant(),
                        reconstructed.getPayload().createdAt().toInstant()),
                () -> assertEquals(original.getPayload().paymentOrderStatus(),
                        reconstructed.getPayload().paymentOrderStatus())
        );
    }

    @Test
    void shouldThrowOutboxDataAccessExceptionWhenPayloadIsInvalidJson() {
        PaymentOutboxEntity corruptedEntity = PaymentOutboxEntity.builder()
                .id(ID)
                .payload("{ invalid-json")
                .build();

        OutboxDataAccessException exception = assertThrows(
                OutboxDataAccessException.class,
                () -> mapper.paymentOutboxEntityToOrderPaymentOutboxMessage(corruptedEntity)
        );

        assertAll("OutboxDataAccessException contract",
                () -> assertEquals("Could not read OrderPaymentOutboxPayload object!", exception.getMessage()),
                () -> assertInstanceOf(JsonProcessingException.class, exception.getCause())
        );
    }

    private static OrderPaymentOutboxMessage buildPaymentOutboxMessage() {
        return OrderPaymentOutboxMessage
                .builder()
                .id(ID)
                .sagaId(SAGA_ID)
                .orderStatus(ORDER_STATUS)
                .sagaStatus(SAGA_STATUS)
                .outboxStatus(OUTBOX_STATUS)
                .createdAt(CREATED_AT)
                .processedAt(PROCESSED_AT)
                .type(SAGA_TYPE)
                .payload(new OrderPaymentOutboxPayload(
                        new OrderId(ORDER_ID),
                        new CustomerId(CUSTOMER_ID),
                        new Money(PRICE),
                        CREATED_AT,
                        PAYMENT_ORDER_STATUS
                ))
                .version(VERSION)
                .build();
    }

    private void assertPayloadJson(String payload) {
        JsonNode jsonNode = assertDoesNotThrow(() -> objectMapper.readTree(payload));

        Set<String> expectedFields = Set.of(
                "order_id",
                "customer_id",
                "price",
                "created_at",
                "payment_order_status"
        );
        Set<String> actualFields = new HashSet<>();
        jsonNode.fieldNames().forEachRemaining(actualFields::add);

        assertAll("Payload JSON contract",
                () -> assertEquals(expectedFields, actualFields),
                () -> assertEquals(ORDER_ID.toString(), jsonNode.get("order_id").asText()),
                () -> assertEquals(CUSTOMER_ID.toString(), jsonNode.get("customer_id").asText()),
                () -> assertEquals(0, PRICE.compareTo(jsonNode.get("price").decimalValue())),
                () -> assertEquals(CREATED_AT.toInstant(), ZonedDateTime.parse(jsonNode.get("created_at").asText()).toInstant()),
                () -> assertEquals(PAYMENT_ORDER_STATUS.name(), jsonNode.get("payment_order_status").asText())
        );
    }
}