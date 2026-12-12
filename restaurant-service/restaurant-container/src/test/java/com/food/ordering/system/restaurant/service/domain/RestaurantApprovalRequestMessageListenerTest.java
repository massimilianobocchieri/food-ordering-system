package com.food.ordering.system.restaurant.service.domain;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.ProductId;
import com.food.ordering.system.domain.valueobject.RestaurantOrderStatus;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.entity.OrderApprovalEntity;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.entity.OrderOutboxEntity;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.outbox.repository.OrderOutboxJpaRepository;
import com.food.ordering.system.restaurant.service.dataaccess.restaurant.repository.OrderApprovalJpaRepository;
import com.food.ordering.system.restaurant.service.domain.dto.RestaurantApprovalRequest;
import com.food.ordering.system.restaurant.service.domain.entity.Product;
import com.food.ordering.system.restaurant.service.domain.ports.input.message.listener.RestaurantApprovalRequestMessageListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.food.ordering.system.domain.saga.SagaConstants.ORDER_SAGA_NAME;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@ActiveProfiles("test")
@SpringBootTest(classes = RestaurantServiceApplication.class)
@Testcontainers
public class RestaurantApprovalRequestMessageListenerTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private RestaurantApprovalRequestMessageListener restaurantApprovalRequestMessageListener;

    @Autowired
    private OrderApprovalJpaRepository orderApprovalJpaRepository;

    @Autowired
    private OrderOutboxJpaRepository orderOutboxJpaRepository;

    private static final String ACTIVE_RESTAURANT_ID = "d215b5f8-0249-4dc5-89a3-51fd148cfb45";
    private static final UUID UNAVAILABLE_PRODUCT_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb47");
    private static final UUID AVAILABLE_PRODUCT_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb48");

    @AfterEach
    void cleanUp() {
        orderOutboxJpaRepository.deleteAll();
        orderApprovalJpaRepository.deleteAll();
    }

    @Test
    void approveOrderPersistsApprovedOrderAndOutboxWhenProductAvailableAndPriceMatches() {
        String sagaId = UUID.randomUUID().toString();
        String orderId = UUID.randomUUID().toString();
        RestaurantApprovalRequest request = buildRequest(
                sagaId,
                orderId,
                new BigDecimal("2.00"),
                List.of(Product.builder()
                        .productId(new ProductId(AVAILABLE_PRODUCT_ID))
                        .quantity(2)
                        .build())
        );

        restaurantApprovalRequestMessageListener.approveOrder(request);

        List<OrderApprovalEntity> approvals = orderApprovalJpaRepository.findAll();
        assertEquals(1, approvals.size());
        assertEquals(UUID.fromString(orderId), approvals.getFirst().getOrderId());
        assertEquals(OrderApprovalStatus.APPROVED, approvals.getFirst().getStatus());

        Optional<OrderOutboxEntity> outbox = orderOutboxJpaRepository
                .findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, UUID.fromString(sagaId), OutboxStatus.STARTED);
        assertTrue(outbox.isPresent());
        assertEquals(OrderApprovalStatus.APPROVED, outbox.get().getApprovalStatus());
    }

    @Test
    void approveOrderRejectsOrderAndWritesRejectedOutboxWhenProductUnavailable() {
        String sagaId = UUID.randomUUID().toString();
        String orderId = UUID.randomUUID().toString();
        RestaurantApprovalRequest request = buildRequest(
                sagaId,
                orderId,
                new BigDecimal("25.00"),
                List.of(Product.builder()
                        .productId(new ProductId(UNAVAILABLE_PRODUCT_ID))
                        .quantity(1)
                        .build())
        );

        restaurantApprovalRequestMessageListener.approveOrder(request);

        List<OrderApprovalEntity> approvals = orderApprovalJpaRepository.findAll();
        assertEquals(1, approvals.size());
        assertEquals(OrderApprovalStatus.REJECTED, approvals.getFirst().getStatus());

        Optional<OrderOutboxEntity> outbox = orderOutboxJpaRepository
                .findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, UUID.fromString(sagaId), OutboxStatus.STARTED);
        assertTrue(outbox.isPresent());
        assertEquals(OrderApprovalStatus.REJECTED, outbox.get().getApprovalStatus());
    }

    @Test
    void approveOrderIsIdempotentWhenOutboxAlreadyCompletedAndEnforcesUniqueConstraintWhileStarted() {
        String sagaId = UUID.randomUUID().toString();
        String orderId = UUID.randomUUID().toString();
        RestaurantApprovalRequest request = buildRequest(
                sagaId,
                orderId,
                new BigDecimal("1.00"),
                List.of(Product.builder()
                        .productId(new ProductId(AVAILABLE_PRODUCT_ID))
                        .quantity(1)
                        .build())
        );

        restaurantApprovalRequestMessageListener.approveOrder(request);

        assertThrows(DataAccessException.class,
                () -> restaurantApprovalRequestMessageListener.approveOrder(request));

        OrderOutboxEntity outbox = orderOutboxJpaRepository
                .findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, UUID.fromString(sagaId), OutboxStatus.STARTED)
                .orElseThrow();
        outbox.setOutboxStatus(OutboxStatus.COMPLETED);
        orderOutboxJpaRepository.save(outbox);

        assertDoesNotThrow(() -> restaurantApprovalRequestMessageListener.approveOrder(request));
        assertEquals(1, orderApprovalJpaRepository.count());
    }

    private static RestaurantApprovalRequest buildRequest(String sagaId,
                                                          String orderId,
                                                          BigDecimal price,
                                                          List<Product> products) {
        return RestaurantApprovalRequest.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(sagaId)
                .orderId(orderId)
                .restaurantId(ACTIVE_RESTAURANT_ID)
                .restaurantOrderStatus(RestaurantOrderStatus.PAID)
                .products(products)
                .price(price)
                .createdAt(Instant.now())
                .build();
    }
}