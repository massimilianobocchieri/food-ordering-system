package com.food.ordering.system.order.service.dataaccess.order.adapter;

import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderEntity;
import com.food.ordering.system.order.service.dataaccess.order.mapper.OrderDataAccessMapper;
import com.food.ordering.system.order.service.dataaccess.order.repository.OrderJpaRepository;
import com.food.ordering.system.order.service.domain.entity.Order;
import com.food.ordering.system.order.service.domain.valueobject.TrackingId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderRepositoryImplTest {

    private static final UUID ORDER_UUID = UUID.randomUUID();
    private static final UUID TRACKING_UUID = UUID.randomUUID();

    @Mock
    private OrderJpaRepository orderJpaRepository;

    @Mock
    private OrderDataAccessMapper orderDataAccessMapper;

    private OrderRepositoryImpl orderRepository;

    @BeforeEach
    void setUp() {
        orderRepository = new OrderRepositoryImpl(orderJpaRepository, orderDataAccessMapper);
    }

    @Test
    @DisplayName("Maps Order to OrderEntity, persists via JPA repository, and maps back to Order")
    void shouldSaveAndReturnMappedOrder() {
        Order inputOrder = mock(Order.class);
        OrderEntity mappedEntity = OrderEntity.builder().id(ORDER_UUID).build();
        OrderEntity savedEntity = OrderEntity.builder().id(ORDER_UUID).build();
        Order expectedOrder = mock(Order.class);

        when(orderDataAccessMapper.orderToOrderEntity(inputOrder)).thenReturn(mappedEntity);
        when(orderJpaRepository.save(mappedEntity)).thenReturn(savedEntity);
        when(orderDataAccessMapper.orderEntityToOrder(savedEntity)).thenReturn(expectedOrder);

        Order result = orderRepository.save(inputOrder);

        assertEquals(expectedOrder, result);
        verify(orderJpaRepository).save(mappedEntity);
    }

    @Test
    @DisplayName("Finds Order by OrderId when present")
    void shouldFindByOrderIdWhenPresent() {
        OrderEntity entity = OrderEntity.builder().id(ORDER_UUID).build();
        Order mappedOrder = mock(Order.class);

        when(orderJpaRepository.findById(ORDER_UUID)).thenReturn(Optional.of(entity));
        when(orderDataAccessMapper.orderEntityToOrder(entity)).thenReturn(mappedOrder);

        Optional<Order> found = orderRepository.findById(new OrderId(ORDER_UUID));

        assertTrue(found.isPresent());
        assertEquals(mappedOrder, found.get());
        verify(orderDataAccessMapper).orderEntityToOrder(entity);
    }

    @Test
    @DisplayName("Returns empty Optional when OrderId is not found")
    void shouldReturnEmptyWhenOrderIdNotFound() {
        when(orderJpaRepository.findById(ORDER_UUID)).thenReturn(Optional.empty());

        Optional<Order> found = orderRepository.findById(new OrderId(ORDER_UUID));

        assertTrue(found.isEmpty());
        verifyNoInteractions(orderDataAccessMapper);
    }

    @Test
    @DisplayName("Finds Order by TrackingId when present")
    void shouldFindByTrackingIdWhenPresent() {
        OrderEntity entity = OrderEntity.builder().id(ORDER_UUID).trackingId(TRACKING_UUID).build();
        Order mappedOrder = mock(Order.class);

        when(orderJpaRepository.findByTrackingId(TRACKING_UUID)).thenReturn(Optional.of(entity));
        when(orderDataAccessMapper.orderEntityToOrder(entity)).thenReturn(mappedOrder);

        Optional<Order> found = orderRepository.findByTrackingId(new TrackingId(TRACKING_UUID));

        assertTrue(found.isPresent());
        assertEquals(mappedOrder, found.get());
        verify(orderDataAccessMapper).orderEntityToOrder(entity);
    }

    @Test
    @DisplayName("Returns empty Optional when TrackingId is not found")
    void shouldReturnEmptyWhenTrackingIdNotFound() {
        when(orderJpaRepository.findByTrackingId(TRACKING_UUID)).thenReturn(Optional.empty());

        Optional<Order> found = orderRepository.findByTrackingId(new TrackingId(TRACKING_UUID));

        assertTrue(found.isEmpty());
        verifyNoInteractions(orderDataAccessMapper);
    }
}