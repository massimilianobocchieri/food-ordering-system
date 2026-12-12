package com.food.ordering.system.order.service.messaging.mapper;

import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.kafka.order.avro.model.CustomerAvroModel;
import com.food.ordering.system.order.service.domain.dto.message.CustomerModel;
import com.food.ordering.system.order.service.domain.dto.message.PaymentResponse;
import com.food.ordering.system.order.service.domain.dto.message.RestaurantApprovalResponse;
import com.food.ordering.system.order.service.messaging.payload.PaymentOrderEventPayload;
import com.food.ordering.system.order.service.messaging.payload.RestaurantOrderEventPayload;
import debezium.payment.order_outbox.Value;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderMessagingDataMapperTest {

    private static final String OUTBOX_ID = UUID.randomUUID().toString();
    private static final String SAGA_ID = UUID.randomUUID().toString();
    private static final String ORDER_ID = UUID.randomUUID().toString();
    private static final String PAYMENT_ID = UUID.randomUUID().toString();
    private static final String RESTAURANT_ID = UUID.randomUUID().toString();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final String CREATED_AT_ISO = "2026-12-12T15:30:00Z";

    private OrderMessagingDataMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new OrderMessagingDataMapper();
    }

    @Test
    @DisplayName("Maps PaymentOrderEventPayload and Debezium payment outbox Value to PaymentResponse")
    void shouldMapPaymentResponseCorrectly() {
        Value avroValue = Value.newBuilder()
                .setId(OUTBOX_ID)
                .setSagaId(SAGA_ID)
                .setCreatedAt(CREATED_AT_ISO)
                .setType("order")
                .setPayload("{}")
                .setPaymentStatus(PaymentStatus.COMPLETED.name())
                .setOutboxStatus("STARTED")
                .setVersion(1)
                .build();

        PaymentOrderEventPayload payload = new PaymentOrderEventPayload(
                PAYMENT_ID,
                CUSTOMER_ID.toString(),
                ORDER_ID,
                new BigDecimal("49.90"),
                ZonedDateTime.parse(CREATED_AT_ISO),
                PaymentStatus.COMPLETED.name(),
                null
        );

        PaymentResponse response = mapper.paymentResponseAvroModelToPaymentResponse(payload, avroValue);

        assertEquals(OUTBOX_ID, response.getId());
        assertEquals(SAGA_ID, response.getSagaId());
        assertEquals(PAYMENT_ID, response.getPaymentId());
        assertEquals(CUSTOMER_ID.toString(), response.getCustomerId());
        assertEquals(ORDER_ID, response.getOrderId());
        assertEquals(new BigDecimal("49.90"), response.getPrice());
        assertEquals(Instant.parse(CREATED_AT_ISO), response.getCreatedAt());
        assertEquals(PaymentStatus.COMPLETED, response.getPaymentStatus());
        assertNotNull(response.getFailureMessages());
        assertTrue(response.getFailureMessages().isEmpty());
    }

    @Test
    @DisplayName("Maps RestaurantOrderEventPayload and Debezium restaurant outbox Value to RestaurantApprovalResponse")
    void shouldMapRestaurantApprovalResponseCorrectly() {
        debezium.restaurant.order_outbox.Value avroValue = debezium.restaurant.order_outbox.Value.newBuilder()
                .setId(OUTBOX_ID)
                .setSagaId(SAGA_ID)
                .setCreatedAt(CREATED_AT_ISO)
                .setType("order")
                .setPayload("{}")
                .setApprovalStatus(OrderApprovalStatus.REJECTED.name())
                .setOutboxStatus("STARTED")
                .setVersion(1)
                .build();

        List<String> failures = List.of("Ingredient unavailable", "Kitchen closed");
        RestaurantOrderEventPayload payload = new RestaurantOrderEventPayload(
                ORDER_ID,
                RESTAURANT_ID,
                ZonedDateTime.ofInstant(Instant.parse(CREATED_AT_ISO), ZoneOffset.UTC),
                OrderApprovalStatus.REJECTED.name(),
                failures
        );

        RestaurantApprovalResponse response =
                mapper.restaurantApprovalResponseAvroModelToRestaurantApprovalResponse(payload, avroValue);

        assertEquals(OUTBOX_ID, response.getId());
        assertEquals(SAGA_ID, response.getSagaId());
        assertEquals(ORDER_ID, response.getOrderId());
        assertEquals(RESTAURANT_ID, response.getRestaurantId());
        assertEquals(Instant.parse(CREATED_AT_ISO), response.getCreatedAt());
        assertEquals(OrderApprovalStatus.REJECTED, response.getOrderApprovalStatus());
        assertEquals(failures, response.getFailureMessages());
    }

    @Test
    @DisplayName("Maps CustomerAvroModel to CustomerModel converting UUID to String")
    void shouldMapCustomerAvroModelToCustomerModel() {
        CustomerAvroModel avroModel = CustomerAvroModel.newBuilder()
                .setId(CUSTOMER_ID)
                .setUsername("user")
                .setFirstName("John")
                .setLastName("Doe")
                .build();

        CustomerModel customerModel = mapper.customerAvroModelToCustomerModel(avroModel);

        assertEquals(CUSTOMER_ID.toString(), customerModel.getId());
        assertEquals("user", customerModel.getUsername());
        assertEquals("John", customerModel.getFirstName());
        assertEquals("Doe", customerModel.getLastName());
    }
}