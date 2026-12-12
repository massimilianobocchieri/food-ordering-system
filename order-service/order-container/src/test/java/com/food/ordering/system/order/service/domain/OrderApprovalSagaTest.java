package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.OrderStatus;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderEntity;
import com.food.ordering.system.order.service.dataaccess.order.repository.OrderJpaRepository;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.entity.PaymentOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.repository.PaymentOutboxJpaRepository;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.entity.ApprovalOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.repository.ApprovalOutboxJpaRepository;
import com.food.ordering.system.order.service.domain.dto.message.RestaurantApprovalResponse;
import com.food.ordering.system.order.service.domain.exception.OrderDomainException;
import com.food.ordering.system.order.service.domain.ports.output.ai.order.noteinterpreter.OrderNoteInterpreter;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import static com.food.ordering.system.domain.saga.SagaConstants.ORDER_SAGA_NAME;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@Slf4j
@ActiveProfiles("test")
@SpringBootTest(classes = OrderServiceApplication.class)
@Sql(value = {"classpath:sql/OrderApprovalSagaTestSetUp.sql"})
@Sql(value = {"classpath:sql/OrderApprovalSagaTestCleanUp.sql"}, executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
@Testcontainers
public class OrderApprovalSagaTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OrderApprovalSaga orderApprovalSaga;

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @Autowired
    private ApprovalOutboxJpaRepository approvalOutboxJpaRepository;

    @Autowired
    private PaymentOutboxJpaRepository paymentOutboxJpaRepository;

    @MockitoBean
    private OrderNoteInterpreter orderNoteInterpreter;

    private static final UUID SAGA_ID = UUID.fromString("15a497c1-0f4b-4eff-b9f4-c402c8c07afa");
    private static final UUID ORDER_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb17");
    private static final UUID RESTAURANT_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb45");

    @Test
    void testDoubleApproval() {
        orderApprovalSaga.process(getApprovalResponse(OrderApprovalStatus.APPROVED, List.of()));
        orderApprovalSaga.process(getApprovalResponse(OrderApprovalStatus.APPROVED, List.of()));

        assertApprovedState();
    }

    @Test
    void testDoubleApprovalWithLatch() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(2);

        Thread thread1 = new Thread(() -> approvalSagaProcessingThread(latch));
        Thread thread2 = new Thread(() -> approvalSagaProcessingThread(latch));

        thread1.start();
        thread2.start();
        latch.await();

        assertApprovedState();
    }

    @Test
    void testApprovalRollbackAndIdempotency() {
        List<String> failures = List.of("Product out of stock", "Kitchen closed");
        RestaurantApprovalResponse rejectedResponse = getApprovalResponse(OrderApprovalStatus.REJECTED, failures);

        orderApprovalSaga.rollback(rejectedResponse);
        orderApprovalSaga.rollback(rejectedResponse);

        Optional<OrderEntity> orderEntity = orderJpaRepository.findById(ORDER_ID);
        assertTrue(orderEntity.isPresent());
        assertEquals(OrderStatus.CANCELLING, orderEntity.get().getOrderStatus());
        assertTrue(orderEntity.get().getFailureMessages().contains("Product out of stock"));

        Optional<ApprovalOutboxEntity> approvalOutbox = approvalOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(SagaStatus.COMPENSATING));
        assertTrue(approvalOutbox.isPresent());
        assertEquals(OrderStatus.CANCELLING, approvalOutbox.get().getOrderStatus());
        assertNotNull(approvalOutbox.get().getProcessedAt());

        Optional<PaymentOutboxEntity> compensatingPaymentOutbox = paymentOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(SagaStatus.COMPENSATING));
        assertTrue(compensatingPaymentOutbox.isPresent());
        assertEquals(OrderStatus.CANCELLING, compensatingPaymentOutbox.get().getOrderStatus());
        assertEquals(OutboxStatus.STARTED, compensatingPaymentOutbox.get().getOutboxStatus());
    }

    private void assertApprovedState() {
        Optional<OrderEntity> orderEntity = orderJpaRepository.findById(ORDER_ID);
        assertTrue(orderEntity.isPresent());
        assertEquals(OrderStatus.APPROVED, orderEntity.get().getOrderStatus());

        Optional<ApprovalOutboxEntity> approvalOutbox = approvalOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(SagaStatus.SUCCEEDED));
        assertTrue(approvalOutbox.isPresent());
        assertEquals(OrderStatus.APPROVED, approvalOutbox.get().getOrderStatus());
        assertNotNull(approvalOutbox.get().getProcessedAt());

        Optional<PaymentOutboxEntity> paymentOutbox = paymentOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(SagaStatus.SUCCEEDED));
        assertTrue(paymentOutbox.isPresent());
        assertEquals(OrderStatus.APPROVED, paymentOutbox.get().getOrderStatus());
        assertNotNull(paymentOutbox.get().getProcessedAt());
    }

    private RestaurantApprovalResponse getApprovalResponse(OrderApprovalStatus status, List<String> failureMessages) {
        return RestaurantApprovalResponse.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(SAGA_ID.toString())
                .orderId(ORDER_ID.toString())
                .restaurantId(RESTAURANT_ID.toString())
                .createdAt(Instant.now())
                .orderApprovalStatus(status)
                .failureMessages(failureMessages)
                .build();
    }

    private void approvalSagaProcessingThread(CountDownLatch latch) {
        try {
            orderApprovalSaga.process(getApprovalResponse(OrderApprovalStatus.APPROVED, List.of()));
        } catch (OptimisticLockingFailureException | OrderDomainException e) {
            log.error("{} occurred for thread {}", e.getClass().getSimpleName(),
                    Thread.currentThread().getName());
        } finally {
            latch.countDown();
        }
    }
}