package com.food.ordering.system.order.service.application.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.valueobject.OrderPreferences;
import com.food.ordering.system.domain.valueobject.OrderStatus;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderEntity;
import com.food.ordering.system.order.service.dataaccess.order.repository.OrderJpaRepository;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.entity.PaymentOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.repository.PaymentOutboxJpaRepository;
import com.food.ordering.system.order.service.domain.OrderServiceApplication;
import com.food.ordering.system.order.service.domain.dto.create.CreateOrderCommand;
import com.food.ordering.system.order.service.domain.dto.create.CreateOrderResponse;
import com.food.ordering.system.order.service.domain.dto.create.OrderAddress;
import com.food.ordering.system.order.service.domain.dto.create.OrderItem;
import com.food.ordering.system.order.service.domain.ports.output.ai.order.noteinterpreter.OrderNoteInterpreter;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Tag("integration")
@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest(classes = OrderServiceApplication.class)
@Sql(value = {"classpath:sql/OrderControllerIntegrationTestSetUp.sql"})
@Sql(value = {"classpath:sql/OrderControllerIntegrationTestCleanUp.sql"}, executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
@Testcontainers
public class OrderControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @Autowired
    private PaymentOutboxJpaRepository paymentOutboxJpaRepository;

    @MockitoBean
    private OrderNoteInterpreter orderNoteInterpreter;

    private static final UUID CUSTOMER_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb41");
    private static final UUID RESTAURANT_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb45");
    private static final UUID PRODUCT_ID_1 = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb47");
    private static final UUID PRODUCT_ID_2 = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb48");
    private static final String API_V1_MEDIA_TYPE = "application/vnd.api.v1+json";

    @Test
    void createAndTrackOrderSuccess() throws Exception {
        CreateOrderCommand command = validCreateOrderCommand(CUSTOMER_ID, new BigDecimal("200.00"), null);

        MvcResult postResult = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(API_V1_MEDIA_TYPE)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(API_V1_MEDIA_TYPE))
                .andExpect(jsonPath("$.orderTrackingId").isNotEmpty())
                .andExpect(jsonPath("$.orderStatus").value("PENDING"))
                .andReturn();

        CreateOrderResponse createdResponse = objectMapper.readValue(
                postResult.getResponse().getContentAsString(),
                CreateOrderResponse.class
        );
        UUID trackingId = createdResponse.getOrderTrackingId();
        assertNotNull(trackingId);

        String locationHeader = postResult.getResponse().getHeader("Location");
        assertNotNull(locationHeader);
        assertTrue(locationHeader.endsWith("/orders/" + trackingId));

        assertOrderAndOutboxPersisted(trackingId, new BigDecimal("200.00"));
        assertOrderTrackedViaApi(trackingId);
    }

    @Test
    void createOrderWithNotesPersistsInterpretedPreferences() throws Exception {
        OrderPreferences interpreted = OrderPreferences.builder()
                .removeIngredients(List.of("onion", "garlic"))
                .specialInstructions("Extra crispy")
                .build();
        AtomicReference<Boolean> transactionActiveDuringInterpret = new AtomicReference<>();
        when(orderNoteInterpreter.interpret(anyString())).thenAnswer(invocation -> {
            transactionActiveDuringInterpret.set(TransactionSynchronizationManager.isActualTransactionActive());
            return interpreted;
        });

        CreateOrderCommand command = validCreateOrderCommand(
                CUSTOMER_ID,
                new BigDecimal("200.00"),
                "No onion or garlic, make it extra crispy"
        );

        MvcResult postResult = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(API_V1_MEDIA_TYPE)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isCreated())
                .andReturn();

        CreateOrderResponse createdResponse = objectMapper.readValue(
                postResult.getResponse().getContentAsString(),
                CreateOrderResponse.class
        );

        Optional<OrderEntity> savedOrder = orderJpaRepository.findByTrackingId(createdResponse.getOrderTrackingId());
        assertTrue(savedOrder.isPresent());
        assertNotNull(savedOrder.get().getOrderPreferences());
        assertEquals(List.of("onion", "garlic"), savedOrder.get().getOrderPreferences().removeIngredients());
        assertEquals("Extra crispy", savedOrder.get().getOrderPreferences().specialInstructions());
        assertNotNull(transactionActiveDuringInterpret.get(), "orderNoteInterpreter.interpret was not invoked");
        assertFalse(transactionActiveDuringInterpret.get(),
                "AI order note interpretation must run outside the DB transaction");
    }

    @Test
    void createOrderWithNonExistentCustomerReturnsBadRequest() throws Exception {
        CreateOrderCommand command = validCreateOrderCommand(UUID.randomUUID(), new BigDecimal("200.00"), null);

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(API_V1_MEDIA_TYPE)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("Could not find customer")));

        assertTrue(orderJpaRepository.findAll().isEmpty());
        assertTrue(paymentOutboxJpaRepository.findAll().isEmpty());
    }

    @Test
    void createOrderWithMismatchedTotalPriceReturnsBadRequest() throws Exception {
        CreateOrderCommand command = validCreateOrderCommand(CUSTOMER_ID, new BigDecimal("999.00"), null);

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(API_V1_MEDIA_TYPE)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("Bad Request"));

        assertTrue(orderJpaRepository.findAll().isEmpty());
        assertTrue(paymentOutboxJpaRepository.findAll().isEmpty());
    }

    @Test
    void getOrderByTrackingIdNotFoundReturnsNotFound() throws Exception {
        UUID unknownTrackingId = UUID.randomUUID();

        mockMvc.perform(get("/orders/{trackingId}", unknownTrackingId)
                        .accept(API_V1_MEDIA_TYPE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("Not Found"))
                .andExpect(jsonPath("$.message", containsString(unknownTrackingId.toString())));
    }

    private void assertOrderAndOutboxPersisted(UUID trackingId, BigDecimal expectedPrice) {
        Optional<OrderEntity> savedOrder = orderJpaRepository.findByTrackingId(trackingId);
        assertTrue(savedOrder.isPresent());
        assertEquals(OrderStatus.PENDING, savedOrder.get().getOrderStatus());
        assertEquals(0, expectedPrice.compareTo(savedOrder.get().getPrice()));

        List<PaymentOutboxEntity> outboxEntries = paymentOutboxJpaRepository.findAll();
        assertEquals(1, outboxEntries.size());
        assertEquals(OutboxStatus.STARTED, outboxEntries.getFirst().getOutboxStatus());
        assertEquals(SagaStatus.STARTED, outboxEntries.getFirst().getSagaStatus());
        assertEquals(OrderStatus.PENDING, outboxEntries.getFirst().getOrderStatus());
    }

    private void assertOrderTrackedViaApi(UUID trackingId) throws Exception {
        mockMvc.perform(get("/orders/{trackingId}", trackingId)
                        .accept(API_V1_MEDIA_TYPE))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(API_V1_MEDIA_TYPE))
                .andExpect(jsonPath("$.orderTrackingId").value(trackingId.toString()))
                .andExpect(jsonPath("$.orderStatus").value("PENDING"));
    }

    private static CreateOrderCommand validCreateOrderCommand(UUID customerId, BigDecimal totalPrice, String notes) {
        return CreateOrderCommand.builder()
                .customerId(customerId)
                .restaurantId(RESTAURANT_ID)
                .price(totalPrice)
                .orderNotes(notes)
                .address(OrderAddress.builder()
                        .street("123 Main Street")
                        .postalCode("10001")
                        .city("New York")
                        .build())
                .items(List.of(
                        OrderItem.builder()
                                .productId(PRODUCT_ID_1)
                                .quantity(3)
                                .price(new BigDecimal("50.00"))
                                .subTotal(new BigDecimal("150.00"))
                                .build(),
                        OrderItem.builder()
                                .productId(PRODUCT_ID_2)
                                .quantity(2)
                                .price(new BigDecimal("25.00"))
                                .subTotal(new BigDecimal("50.00"))
                                .build()
                ))
                .build();
    }
}