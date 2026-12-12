package com.food.ordering.system.order.service.dataaccess.outbox.payment.adapter;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.entity.PaymentOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.mapper.PaymentOutboxDataAccessMapper;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.repository.PaymentOutboxJpaRepository;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentOutboxRepositoryImplTest {

    private static final String SAGA_TYPE = "OrderProcessingSaga";
    private static final UUID SAGA_ID = UUID.randomUUID();

    @Mock
    private PaymentOutboxJpaRepository paymentOutboxJpaRepository;

    @Mock
    private PaymentOutboxDataAccessMapper paymentOutboxDataAccessMapper;

    private PaymentOutboxRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new PaymentOutboxRepositoryImpl(paymentOutboxJpaRepository, paymentOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Maps OrderPaymentOutboxMessage, saves via JPA repository, and maps back")
    void shouldSaveAndReturnMappedOutboxMessage() {
        OrderPaymentOutboxMessage input = mock(OrderPaymentOutboxMessage.class);
        PaymentOutboxEntity mappedEntity = PaymentOutboxEntity.builder().sagaId(SAGA_ID).build();
        PaymentOutboxEntity savedEntity = PaymentOutboxEntity.builder().sagaId(SAGA_ID).build();
        OrderPaymentOutboxMessage expected = mock(OrderPaymentOutboxMessage.class);

        when(paymentOutboxDataAccessMapper.orderPaymentOutboxMessageToOutboxEntity(input)).thenReturn(mappedEntity);
        when(paymentOutboxJpaRepository.save(mappedEntity)).thenReturn(savedEntity);
        when(paymentOutboxDataAccessMapper.paymentOutboxEntityToOrderPaymentOutboxMessage(savedEntity)).thenReturn(expected);

        OrderPaymentOutboxMessage result = repository.save(input);

        assertEquals(expected, result);
        verify(paymentOutboxJpaRepository).save(mappedEntity);
    }

    @Test
    @DisplayName("Finds and maps outbox messages when matching entities exist")
    void shouldFindByTypeAndOutboxStatusAndSagaStatusWhenPresent() {
        PaymentOutboxEntity entity = PaymentOutboxEntity.builder().sagaId(SAGA_ID).build();
        OrderPaymentOutboxMessage mappedMessage = mock(OrderPaymentOutboxMessage.class);

        when(paymentOutboxJpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.STARTED, List.of(SagaStatus.STARTED, SagaStatus.COMPENSATING)))
                .thenReturn(Optional.of(List.of(entity)));
        when(paymentOutboxDataAccessMapper.paymentOutboxEntityToOrderPaymentOutboxMessage(entity))
                .thenReturn(mappedMessage);

        Optional<List<OrderPaymentOutboxMessage>> result = repository.findByTypeAndOutBoxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.STARTED, SagaStatus.STARTED, SagaStatus.COMPENSATING);

        assertTrue(result.isPresent());
        assertEquals(List.of(mappedMessage), result.get());
    }

    @Test
    @DisplayName("Returns empty Optional when JPA repository returns Optional.empty()")
    void shouldReturnEmptyWhenFindByStatusesReturnsEmptyOptional() {
        when(paymentOutboxJpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.STARTED, List.of(SagaStatus.STARTED)))
                .thenReturn(Optional.empty());

        Optional<List<OrderPaymentOutboxMessage>> result = repository.findByTypeAndOutBoxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.STARTED, SagaStatus.STARTED);

        assertTrue(result.isEmpty());
        verifyNoInteractions(paymentOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Returns empty Optional when JPA repository returns an empty list inside Optional")
    void shouldReturnEmptyWhenFindByStatusesReturnsEmptyList() {
        when(paymentOutboxJpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.STARTED, List.of(SagaStatus.STARTED)))
                .thenReturn(Optional.of(List.of()));

        Optional<List<OrderPaymentOutboxMessage>> result = repository.findByTypeAndOutBoxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.STARTED, SagaStatus.STARTED);

        assertTrue(result.isEmpty());
        verifyNoInteractions(paymentOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Finds and maps single outbox message by type, sagaId, and sagaStatus when present")
    void shouldFindByTypeAndSagaIdAndSagaStatusWhenPresent() {
        PaymentOutboxEntity entity = PaymentOutboxEntity.builder().sagaId(SAGA_ID).build();
        OrderPaymentOutboxMessage mappedMessage = mock(OrderPaymentOutboxMessage.class);

        when(paymentOutboxJpaRepository.findByTypeAndSagaIdAndSagaStatusIn(
                SAGA_TYPE, SAGA_ID, List.of(SagaStatus.PROCESSING)))
                .thenReturn(Optional.of(entity));
        when(paymentOutboxDataAccessMapper.paymentOutboxEntityToOrderPaymentOutboxMessage(entity))
                .thenReturn(mappedMessage);

        Optional<OrderPaymentOutboxMessage> result = repository.findByTypeAndSagaIdAndSagaStatus(
                SAGA_TYPE, SAGA_ID, SagaStatus.PROCESSING);

        assertTrue(result.isPresent());
        assertEquals(mappedMessage, result.get());
    }

    @Test
    @DisplayName("Returns empty Optional when outbox message by sagaId is not found")
    void shouldReturnEmptyWhenFindBySagaIdNotFound() {
        when(paymentOutboxJpaRepository.findByTypeAndSagaIdAndSagaStatusIn(
                SAGA_TYPE, SAGA_ID, List.of(SagaStatus.PROCESSING)))
                .thenReturn(Optional.empty());

        Optional<OrderPaymentOutboxMessage> result = repository.findByTypeAndSagaIdAndSagaStatus(
                SAGA_TYPE, SAGA_ID, SagaStatus.PROCESSING);

        assertTrue(result.isEmpty());
        verifyNoInteractions(paymentOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Delegates deleteByTypeAndOutboxStatusAndSagaStatus to JPA repository")
    void shouldDeleteByTypeAndOutboxStatusAndSagaStatus() {
        repository.deleteByTypeAndOutboxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.COMPLETED, SagaStatus.SUCCEEDED, SagaStatus.COMPENSATED);

        verify(paymentOutboxJpaRepository).deleteByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.COMPLETED, List.of(SagaStatus.SUCCEEDED, SagaStatus.COMPENSATED));
    }
}