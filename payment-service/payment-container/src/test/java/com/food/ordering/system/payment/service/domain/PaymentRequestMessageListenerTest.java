package com.food.ordering.system.payment.service.domain;

import com.food.ordering.system.domain.valueobject.PaymentOrderStatus;
import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.outbox.OutboxStatus;
import com.food.ordering.system.payment.service.dataaccess.outbox.entity.OrderOutboxEntity;
import com.food.ordering.system.payment.service.dataaccess.outbox.repository.OrderOutboxJpaRepository;
import com.food.ordering.system.payment.service.dataaccess.payment.repository.PaymentJpaRepository;
import com.food.ordering.system.payment.service.domain.dto.PaymentRequest;
import com.food.ordering.system.payment.service.domain.ports.input.message.listener.PaymentRequestMessageListener;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import static com.food.ordering.system.saga.order.SagaConstants.ORDER_SAGA_NAME;
import static org.junit.jupiter.api.Assertions.*;

@Slf4j
@SpringBootTest(classes = PaymentServiceApplication.class)
public class PaymentRequestMessageListenerTest {

    private final static String CUSTOMER_ID = "d215b5f8-0249-4dc5-89a3-51fd148cfb41";
    private final static BigDecimal PRICE = new BigDecimal("100");

    @Autowired
    private PaymentRequestMessageListener paymentRequestMessageListener;

    @Autowired
    private OrderOutboxJpaRepository orderOutboxJpaRepository;

    @Autowired
    private PaymentJpaRepository paymentJpaRepository;

    @Test
    void testPayment() {
        String sagaId = UUID.randomUUID().toString();

        paymentRequestMessageListener.completePayment(getPaymentRequest(sagaId));

        assertThatOrderOutboxIsPersisted(sagaId);
    }

    @Test
    void testDoublePayment() {
        String sagaId = UUID.randomUUID().toString();

        paymentRequestMessageListener.completePayment(getPaymentRequest(sagaId));

        assertUniqueConstraintViolationExceptionOnDoublePayment(sagaId, paymentRequestMessageListener::completePayment);
        assertThatOrderOutboxIsPersisted(sagaId);
    }

    @Test
    void testDoublePaymentWithThreads() {
        String sagaId = UUID.randomUUID().toString();

        try (ExecutorService executorService = Executors.newFixedThreadPool(2)) {
            executorService.invokeAll(createCompletePaymentTasksWithSameSagaId(sagaId));
        } catch (InterruptedException e) {
            log.error("Error calling complete payment!", e);
        }

        assertThatOrderOutboxIsPersisted(sagaId);
    }

    @SuppressWarnings("OptionalGetWithoutIsPresent")
    @Test
    void testDoublePaymentWithCompletedOutbox() {
        String sagaId = UUID.randomUUID().toString();
        String orderId = UUID.randomUUID().toString();

        paymentRequestMessageListener.completePayment(getPaymentRequest(sagaId, orderId));

        Optional<OrderOutboxEntity> outboxOptional = orderOutboxJpaRepository
                .findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
                        ORDER_SAGA_NAME,
                        UUID.fromString(sagaId),
                        PaymentStatus.COMPLETED,
                        OutboxStatus.STARTED
                );
        assertThatOnlyOneRowWithStatusStartedIsInOrderOutbox(outboxOptional);

        moveOrderOutboxEntityToCompleted(outboxOptional.get());

        callSecondPaymentCompletionAndExpectNoException(sagaId, orderId);
        assertThatOnlyOnePaymentIsPresentAndOneOrderOutboxItemWithCompletedStatus(sagaId, orderId);
    }

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static void assertThatOnlyOneRowWithStatusStartedIsInOrderOutbox(Optional<OrderOutboxEntity> outboxOptional) {
        assertTrue(outboxOptional.isPresent());
        assertEquals(OutboxStatus.STARTED, outboxOptional.get().getOutboxStatus());
    }

    private void assertThatOnlyOnePaymentIsPresentAndOneOrderOutboxItemWithCompletedStatus(String sagaId, String orderId) {
        assertEquals(1L, paymentJpaRepository.findAll().stream()
                .filter(p -> p.getOrderId().equals(UUID.fromString(orderId)))
                .count());

        assertTrue(orderOutboxJpaRepository
                .findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
                        ORDER_SAGA_NAME,
                        UUID.fromString(sagaId),
                        PaymentStatus.COMPLETED,
                        OutboxStatus.COMPLETED
                )
                .isPresent());
    }

    private void callSecondPaymentCompletionAndExpectNoException(String sagaId, String orderId) {
        assertDoesNotThrow(() -> paymentRequestMessageListener.completePayment(getPaymentRequest(sagaId, orderId)));
    }

    private void moveOrderOutboxEntityToCompleted(OrderOutboxEntity outboxEntity) {
        outboxEntity.setOutboxStatus(OutboxStatus.COMPLETED);
        orderOutboxJpaRepository.save(outboxEntity);
    }

    private List<Callable<Object>> createCompletePaymentTasksWithSameSagaId(String sagaId) {
        return List.of(
                Executors.callable(() -> createCompletePaymentTask(sagaId)),
                Executors.callable(() -> createCompletePaymentTask(sagaId))
        );
    }

    private void createCompletePaymentTask(String sagaId) {
        try {
            paymentRequestMessageListener.completePayment(getPaymentRequest(sagaId));
        } catch (DataAccessException e) {
            log.error("DataAccessException occurred for {} with sql state: {}",
                    Thread.currentThread().getName(), fromDataAccessExceptionToPSQLException(e).getSQLState());
        }
    }

    private void assertUniqueConstraintViolationExceptionOnDoublePayment(String sagaId,
                                                                         Consumer<PaymentRequest> paymentCompletionConsumer) {
        DataAccessException dataAccessException = assertThrows(DataAccessException.class,
                () -> paymentCompletionConsumer.accept(getPaymentRequest(sagaId)));
        assertEquals(PSQLState.UNIQUE_VIOLATION.getState(),
                fromDataAccessExceptionToPSQLException(dataAccessException).getSQLState());
    }

    private void assertThatOrderOutboxIsPersisted(String sagaId) {
        assertTrue(orderOutboxJpaRepository
                .findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(ORDER_SAGA_NAME,
                        UUID.fromString(sagaId),
                        PaymentStatus.COMPLETED,
                        OutboxStatus.STARTED)
                .isPresent());
    }

    private PaymentRequest getPaymentRequest(String sagaId) {
        return getPaymentRequest(sagaId, UUID.randomUUID().toString());
    }

    private PaymentRequest getPaymentRequest(String sagaId, String orderId) {
        return PaymentRequest.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(sagaId)
                .orderId(orderId)
                .paymentOrderStatus(PaymentOrderStatus.PENDING)
                .customerId(CUSTOMER_ID)
                .price(PRICE)
                .createdAt(Instant.now())
                .build();
    }

    private static PSQLException
    fromDataAccessExceptionToPSQLException(DataAccessException dataAccessException) {
        return (PSQLException) Objects.requireNonNull(dataAccessException.getRootCause());
    }
}
