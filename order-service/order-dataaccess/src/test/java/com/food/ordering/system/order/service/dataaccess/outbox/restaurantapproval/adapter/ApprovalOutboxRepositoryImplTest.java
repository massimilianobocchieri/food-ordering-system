package com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.adapter;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.entity.ApprovalOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.mapper.ApprovalOutboxDataAccessMapper;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.repository.ApprovalOutboxJpaRepository;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxMessage;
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
class ApprovalOutboxRepositoryImplTest {

    private static final String SAGA_TYPE = "OrderProcessingSaga";
    private static final UUID SAGA_ID = UUID.randomUUID();

    @Mock
    private ApprovalOutboxJpaRepository approvalOutboxJpaRepository;

    @Mock
    private ApprovalOutboxDataAccessMapper approvalOutboxDataAccessMapper;

    private ApprovalOutboxRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ApprovalOutboxRepositoryImpl(approvalOutboxJpaRepository, approvalOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Maps OrderApprovalOutboxMessage, saves via JPA repository, and maps back")
    void shouldSaveAndReturnMappedOutboxMessage() {
        OrderApprovalOutboxMessage input = mock(OrderApprovalOutboxMessage.class);
        ApprovalOutboxEntity mappedEntity = ApprovalOutboxEntity.builder().sagaId(SAGA_ID).build();
        ApprovalOutboxEntity savedEntity = ApprovalOutboxEntity.builder().sagaId(SAGA_ID).build();
        OrderApprovalOutboxMessage expected = mock(OrderApprovalOutboxMessage.class);

        when(approvalOutboxDataAccessMapper.orderApprovalOutboxMessageToOutboxEntity(input)).thenReturn(mappedEntity);
        when(approvalOutboxJpaRepository.save(mappedEntity)).thenReturn(savedEntity);
        when(approvalOutboxDataAccessMapper.approvalOutboxEntityToOrderApprovalOutboxMessage(savedEntity))
                .thenReturn(expected);

        OrderApprovalOutboxMessage result = repository.save(input);

        assertEquals(expected, result);
        verify(approvalOutboxJpaRepository).save(mappedEntity);
    }

    @Test
    @DisplayName("Finds and maps outbox messages when matching entities exist")
    void shouldFindByTypeAndOutboxStatusAndSagaStatusWhenPresent() {
        ApprovalOutboxEntity entity = ApprovalOutboxEntity.builder().sagaId(SAGA_ID).build();
        OrderApprovalOutboxMessage mappedMessage = mock(OrderApprovalOutboxMessage.class);

        when(approvalOutboxJpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.STARTED, List.of(SagaStatus.PROCESSING, SagaStatus.COMPENSATING)))
                .thenReturn(Optional.of(List.of(entity)));
        when(approvalOutboxDataAccessMapper.approvalOutboxEntityToOrderApprovalOutboxMessage(entity))
                .thenReturn(mappedMessage);

        Optional<List<OrderApprovalOutboxMessage>> result = repository.findByTypeAndOutBoxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.STARTED, SagaStatus.PROCESSING, SagaStatus.COMPENSATING);

        assertTrue(result.isPresent());
        assertEquals(List.of(mappedMessage), result.get());
    }

    @Test
    @DisplayName("Returns empty Optional when JPA repository returns Optional.empty()")
    void shouldReturnEmptyWhenFindByStatusesReturnsEmptyOptional() {
        when(approvalOutboxJpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.STARTED, List.of(SagaStatus.PROCESSING)))
                .thenReturn(Optional.empty());

        Optional<List<OrderApprovalOutboxMessage>> result = repository.findByTypeAndOutBoxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.STARTED, SagaStatus.PROCESSING);

        assertTrue(result.isEmpty());
        verifyNoInteractions(approvalOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Returns empty Optional when JPA repository returns an empty list inside Optional")
    void shouldReturnEmptyWhenFindByStatusesReturnsEmptyList() {
        when(approvalOutboxJpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.STARTED, List.of(SagaStatus.PROCESSING)))
                .thenReturn(Optional.of(List.of()));

        Optional<List<OrderApprovalOutboxMessage>> result = repository.findByTypeAndOutBoxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.STARTED, SagaStatus.PROCESSING);

        assertTrue(result.isEmpty());
        verifyNoInteractions(approvalOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Finds and maps single outbox message by type, sagaId, and sagaStatus when present")
    void shouldFindByTypeAndSagaIdAndSagaStatusWhenPresent() {
        ApprovalOutboxEntity entity = ApprovalOutboxEntity.builder().sagaId(SAGA_ID).build();
        OrderApprovalOutboxMessage mappedMessage = mock(OrderApprovalOutboxMessage.class);

        when(approvalOutboxJpaRepository.findByTypeAndSagaIdAndSagaStatusIn(
                SAGA_TYPE, SAGA_ID, List.of(SagaStatus.PROCESSING)))
                .thenReturn(Optional.of(entity));
        when(approvalOutboxDataAccessMapper.approvalOutboxEntityToOrderApprovalOutboxMessage(entity))
                .thenReturn(mappedMessage);

        Optional<OrderApprovalOutboxMessage> result = repository.findByTypeAndSagaIdAndSagaStatus(
                SAGA_TYPE, SAGA_ID, SagaStatus.PROCESSING);

        assertTrue(result.isPresent());
        assertEquals(mappedMessage, result.get());
    }

    @Test
    @DisplayName("Returns empty Optional when outbox message by sagaId is not found")
    void shouldReturnEmptyWhenFindBySagaIdNotFound() {
        when(approvalOutboxJpaRepository.findByTypeAndSagaIdAndSagaStatusIn(
                SAGA_TYPE, SAGA_ID, List.of(SagaStatus.PROCESSING)))
                .thenReturn(Optional.empty());

        Optional<OrderApprovalOutboxMessage> result = repository.findByTypeAndSagaIdAndSagaStatus(
                SAGA_TYPE, SAGA_ID, SagaStatus.PROCESSING);

        assertTrue(result.isEmpty());
        verifyNoInteractions(approvalOutboxDataAccessMapper);
    }

    @Test
    @DisplayName("Delegates deleteByTypeAndOutboxStatusAndSagaStatus to JPA repository")
    void shouldDeleteByTypeAndOutboxStatusAndSagaStatus() {
        repository.deleteByTypeAndOutboxStatusAndSagaStatus(
                SAGA_TYPE, OutboxStatus.COMPLETED, SagaStatus.SUCCEEDED, SagaStatus.COMPENSATED);

        verify(approvalOutboxJpaRepository).deleteByTypeAndOutboxStatusAndSagaStatusIn(
                SAGA_TYPE, OutboxStatus.COMPLETED, List.of(SagaStatus.SUCCEEDED, SagaStatus.COMPENSATED));
    }
}