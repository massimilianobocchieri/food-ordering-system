package com.food.ordering.system.order.service.application.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.food.ordering.system.ai.exception.AIOrderNoteInterpreterException;
import com.food.ordering.system.domain.valueobject.OrderStatus;
import com.food.ordering.system.order.service.application.exception.handler.OrderGlobalExceptionHandler;
import com.food.ordering.system.order.service.domain.dto.create.CreateOrderCommand;
import com.food.ordering.system.order.service.domain.dto.create.CreateOrderResponse;
import com.food.ordering.system.order.service.domain.dto.create.OrderAddress;
import com.food.ordering.system.order.service.domain.dto.create.OrderItem;
import com.food.ordering.system.order.service.domain.dto.track.TrackOrderQuery;
import com.food.ordering.system.order.service.domain.dto.track.TrackOrderResponse;
import com.food.ordering.system.order.service.domain.exception.OrderDomainException;
import com.food.ordering.system.order.service.domain.exception.OrderNotFoundException;
import com.food.ordering.system.order.service.domain.ports.input.service.OrderApplicationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest
@ContextConfiguration(classes = {OrderController.class, OrderGlobalExceptionHandler.class})
class OrderControllerTest {

    private static final String VND_API_V1_JSON = "application/vnd.api.v1+json";
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID TRACKING_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OrderApplicationService orderApplicationService;

    @Test
    @DisplayName("POST /orders: returns 201 Created with Location header and CreateOrderResponse when command is valid")
    void shouldCreateOrderAndReturnCreated() throws Exception {
        CreateOrderCommand command = buildCreateOrderCommand();
        CreateOrderResponse response = CreateOrderResponse.builder()
                .orderTrackingId(TRACKING_ID)
                .orderStatus(OrderStatus.PENDING)
                .message("Order created successfully")
                .build();

        when(orderApplicationService.createOrder(any(CreateOrderCommand.class))).thenReturn(response);

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(VND_API_V1_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/orders/" + TRACKING_ID))
                .andExpect(content().contentType(VND_API_V1_JSON))
                .andExpect(jsonPath("$.orderTrackingId").value(TRACKING_ID.toString()))
                .andExpect(jsonPath("$.orderStatus").value("PENDING"))
                .andExpect(jsonPath("$.message").value("Order created successfully"));
    }

    @Test
    @DisplayName("POST /orders: returns 400 Bad Request when OrderDomainException is thrown")
    void shouldReturnBadRequestWhenOrderDomainExceptionIsThrown() throws Exception {
        CreateOrderCommand command = buildCreateOrderCommand();

        when(orderApplicationService.createOrder(any(CreateOrderCommand.class)))
                .thenThrow(new OrderDomainException("Restaurant is currently not active!"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(VND_API_V1_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Restaurant is currently not active!"));
    }

    @Test
    @DisplayName("POST /orders: returns 500 Internal Server Error when AIOrderNoteInterpreterException is thrown")
    void shouldReturnInternalServerErrorWhenAIOrderNoteInterpreterExceptionIsThrown() throws Exception {
        CreateOrderCommand command = buildCreateOrderCommand();

        when(orderApplicationService.createOrder(any(CreateOrderCommand.class)))
                .thenThrow(new AIOrderNoteInterpreterException("AI note interpretation failed"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(VND_API_V1_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("AI note interpretation failed"));
    }

    @Test
    @DisplayName("GET /orders/{trackingId}: returns 200 OK with TrackOrderResponse when order exists")
    void shouldTrackOrderAndReturnOk() throws Exception {
        TrackOrderResponse response = TrackOrderResponse.builder()
                .orderTrackingId(TRACKING_ID)
                .orderStatus(OrderStatus.PAID)
                .failureMessages(List.of())
                .build();

        when(orderApplicationService.trackOrder(any(TrackOrderQuery.class))).thenReturn(response);

        mockMvc.perform(get("/orders/{trackingId}", TRACKING_ID)
                        .accept(VND_API_V1_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(VND_API_V1_JSON))
                .andExpect(jsonPath("$.orderTrackingId").value(TRACKING_ID.toString()))
                .andExpect(jsonPath("$.orderStatus").value("PAID"));
    }

    @Test
    @DisplayName("GET /orders/{trackingId}: returns 404 Not Found when OrderNotFoundException is thrown")
    void shouldReturnNotFoundWhenOrderNotFoundExceptionIsThrown() throws Exception {
        when(orderApplicationService.trackOrder(any(TrackOrderQuery.class)))
                .thenThrow(new OrderNotFoundException("Could not find order with tracking id: " + TRACKING_ID));

        mockMvc.perform(get("/orders/{trackingId}", TRACKING_ID)
                        .accept(VND_API_V1_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Could not find order with tracking id: " + TRACKING_ID));
    }

    @Test
    @DisplayName("GET /orders/{trackingId}: returns 400 Bad Request when trackingId is not a valid UUID")
    void shouldReturnBadRequestWhenTrackingIdIsInvalidUuid() throws Exception {
        mockMvc.perform(get("/orders/{trackingId}", "not-a-valid-uuid")
                        .accept(VND_API_V1_JSON))
                .andExpect(status().isBadRequest());
    }

    private static CreateOrderCommand buildCreateOrderCommand() {
        return CreateOrderCommand.builder()
                .customerId(CUSTOMER_ID)
                .restaurantId(RESTAURANT_ID)
                .price(new BigDecimal("200.00"))
                .items(List.of(OrderItem.builder()
                        .productId(PRODUCT_ID)
                        .quantity(2)
                        .price(new BigDecimal("100.00"))
                        .subTotal(new BigDecimal("200.00"))
                        .build()))
                .address(OrderAddress.builder()
                        .street("123 Main Street")
                        .postalCode("10001")
                        .city("New York")
                        .build())
                .build();
    }
}