package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.order.service.domain.dto.message.RestaurantApprovalResponse;
import com.food.ordering.system.order.service.domain.entity.Order;
import com.food.ordering.system.order.service.domain.entity.OrderItem;
import com.food.ordering.system.order.service.domain.entity.Product;
import com.food.ordering.system.order.service.domain.event.OrderCancelledEvent;
import com.food.ordering.system.order.service.domain.exception.OrderDomainException;
import com.food.ordering.system.order.service.domain.mapper.OrderDataMapper;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxPayload;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxPayload;
import com.food.ordering.system.order.service.domain.outbox.scheduler.approval.ApprovalOutboxHelper;
import com.food.ordering.system.order.service.domain.outbox.scheduler.payment.PaymentOutboxHelper;
import com.food.ordering.system.order.service.domain.valueobject.OrderItemId;
import com.food.ordering.system.order.service.domain.valueobject.StreetAddress;
import com.food.ordering.system.order.service.domain.valueobject.TrackingId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.food.ordering.system.domain.DomainConstants.UTC;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderApprovalSagaTest {

    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final BigDecimal PRICE = new BigDecimal("100.00");
    private static final String SAGA_TYPE = "ORDER_SAGA";

    @Mock
    private OrderDomainService orderDomainService;
    @Mock
    private OrderSagaHelper orderSagaHelper;
    @Mock
    private PaymentOutboxHelper paymentOutboxHelper;
    @Mock
    private ApprovalOutboxHelper approvalOutboxHelper;
    @Mock
    private OrderDataMapper orderDataMapper;

    @InjectMocks
    private OrderApprovalSaga orderApprovalSaga;

    @Captor
    private ArgumentCaptor<OrderApprovalOutboxMessage> approvalOutboxCaptor;
    @Captor
    private ArgumentCaptor<OrderPaymentOutboxMessage> paymentOutboxCaptor;

    private Order paidOrder;
    private OrderApprovalOutboxMessage approvalOutboxMessage;

    @BeforeEach
    void setUp() {
        paidOrder = buildPaidOrder();
        approvalOutboxMessage = OrderApprovalOutboxMessage.builder()
                .id(UUID.randomUUID())
                .sagaId(SAGA_ID)
                .createdAt(ZonedDateTime.now(ZoneId.of(UTC)))
                .type(SAGA_TYPE)
                .payload(mock(OrderApprovalOutboxPayload.class))
                .orderStatus(OrderStatus.PAID)
                .sagaStatus(SagaStatus.PROCESSING)
                .outboxStatus(OutboxStatus.COMPLETED)
                .version(0)
                .build();
    }

    @Test
    @DisplayName("process: approves PAID order and updates both approval and payment outbox messages to SUCCEEDED")
    void shouldApproveOrderAndUpdateBothOutboxesWhenSagaIsProcessing() {
        RestaurantApprovalResponse response = buildApprovalResponse(OrderApprovalStatus.APPROVED, List.of());
        OrderPaymentOutboxMessage paymentOutboxMessage = OrderPaymentOutboxMessage.builder()
                .id(UUID.randomUUID())
                .sagaId(SAGA_ID)
                .createdAt(ZonedDateTime.now(ZoneId.of(UTC)))
                .type(SAGA_TYPE)
                .payload(mock(OrderPaymentOutboxPayload.class))
                .orderStatus(OrderStatus.PAID)
                .sagaStatus(SagaStatus.PROCESSING)
                .outboxStatus(OutboxStatus.COMPLETED)
                .version(0)
                .build();

        when(approvalOutboxHelper.getApprovalOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.of(approvalOutboxMessage));
        when(orderSagaHelper.findOrder(ORDER_ID.toString())).thenReturn(paidOrder);
        doAnswer(invocation -> {
            paidOrder.approve();
            return null;
        }).when(orderDomainService).approveOrder(paidOrder);
        when(orderSagaHelper.orderStatusToSagaStatus(OrderStatus.APPROVED)).thenReturn(SagaStatus.SUCCEEDED);
        when(paymentOutboxHelper.getPaymentOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.of(paymentOutboxMessage));

        orderApprovalSaga.process(response);

        verify(orderSagaHelper).saveOrder(paidOrder);
        verify(approvalOutboxHelper).save(approvalOutboxCaptor.capture());
        verify(paymentOutboxHelper).save(paymentOutboxCaptor.capture());

        OrderApprovalOutboxMessage savedApprovalOutbox = approvalOutboxCaptor.getValue();
        OrderPaymentOutboxMessage savedPaymentOutbox = paymentOutboxCaptor.getValue();

        assertAll("Approved state across Order, ApprovalOutbox and PaymentOutbox",
                () -> assertEquals(OrderStatus.APPROVED, paidOrder.getOrderStatus()),
                () -> assertEquals(OrderStatus.APPROVED, savedApprovalOutbox.getOrderStatus()),
                () -> assertEquals(SagaStatus.SUCCEEDED, savedApprovalOutbox.getSagaStatus()),
                () -> assertNotNull(savedApprovalOutbox.getProcessedAt()),
                () -> assertEquals(OrderStatus.APPROVED, savedPaymentOutbox.getOrderStatus()),
                () -> assertEquals(SagaStatus.SUCCEEDED, savedPaymentOutbox.getSagaStatus()),
                () -> assertNotNull(savedPaymentOutbox.getProcessedAt())
        );
    }

    @Test
    @DisplayName("process: throws OrderDomainException when payment outbox message in PROCESSING is missing")
    void shouldThrowExceptionWhenPaymentOutboxMessageIsMissingDuringApproval() {
        RestaurantApprovalResponse response = buildApprovalResponse(OrderApprovalStatus.APPROVED, List.of());

        when(approvalOutboxHelper.getApprovalOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.of(approvalOutboxMessage));
        when(orderSagaHelper.findOrder(ORDER_ID.toString())).thenReturn(paidOrder);
        doAnswer(invocation -> {
            paidOrder.approve();
            return null;
        }).when(orderDomainService).approveOrder(paidOrder);
        when(orderSagaHelper.orderStatusToSagaStatus(OrderStatus.APPROVED)).thenReturn(SagaStatus.SUCCEEDED);
        when(paymentOutboxHelper.getPaymentOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.empty());

        OrderDomainException exception = assertThrows(OrderDomainException.class,
                () -> orderApprovalSaga.process(response));

        assertTrue(exception.getMessage().contains(SagaStatus.PROCESSING.name()));
        verify(paymentOutboxHelper, never()).save(any());
    }

    @Test
    @DisplayName("process: skips duplicate approval response gracefully when outbox message is already processed (idempotency)")
    void shouldSkipApprovalWhenApprovalOutboxMessageAlreadyProcessed() {
        RestaurantApprovalResponse duplicateResponse = buildApprovalResponse(OrderApprovalStatus.APPROVED, List.of());
        when(approvalOutboxHelper.getApprovalOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.empty());

        orderApprovalSaga.process(duplicateResponse);

        verifyNoInteractions(orderSagaHelper, orderDomainService, paymentOutboxHelper, orderDataMapper);
        verify(approvalOutboxHelper, never()).save(any());
    }

    @Test
    @DisplayName("rollback: transitions PAID order to CANCELLING, updates approval outbox to COMPENSATING and creates STARTED payment outbox message")
    void shouldInitiatePaymentCancellationAndCreateCompensatingPaymentOutboxWhenRestaurantRejects() {
        List<String> failureMessages = List.of("Product out of stock");
        RestaurantApprovalResponse rejectedResponse = buildApprovalResponse(OrderApprovalStatus.REJECTED, failureMessages);
        OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(paidOrder, ZonedDateTime.now(ZoneId.of(UTC)));
        OrderPaymentOutboxPayload paymentPayload = mock(OrderPaymentOutboxPayload.class);

        when(approvalOutboxHelper.getApprovalOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.of(approvalOutboxMessage));
        when(orderSagaHelper.findOrder(ORDER_ID.toString())).thenReturn(paidOrder);
        when(orderDomainService.cancelOrderPayment(paidOrder, failureMessages)).thenAnswer(invocation -> {
            paidOrder.initCancel(failureMessages);
            return cancelledEvent;
        });
        when(orderSagaHelper.orderStatusToSagaStatus(OrderStatus.CANCELLING)).thenReturn(SagaStatus.COMPENSATING);
        when(orderDataMapper.orderCancelledEventToOrderPaymentOutboxPayload(cancelledEvent)).thenReturn(paymentPayload);

        orderApprovalSaga.rollback(rejectedResponse);

        verify(orderSagaHelper).saveOrder(paidOrder);
        verify(approvalOutboxHelper).save(approvalOutboxCaptor.capture());
        verify(paymentOutboxHelper).savePaymentOutboxMessage(
                eq(paymentPayload),
                eq(OrderStatus.CANCELLING),
                eq(SagaStatus.COMPENSATING),
                eq(OutboxStatus.STARTED),
                eq(SAGA_ID)
        );

        OrderApprovalOutboxMessage savedApprovalOutbox = approvalOutboxCaptor.getValue();
        assertAll("Compensating state after restaurant rejection",
                () -> assertEquals(OrderStatus.CANCELLING, paidOrder.getOrderStatus()),
                () -> assertEquals(failureMessages, paidOrder.getFailureMessages()),
                () -> assertEquals(OrderStatus.CANCELLING, savedApprovalOutbox.getOrderStatus()),
                () -> assertEquals(SagaStatus.COMPENSATING, savedApprovalOutbox.getSagaStatus()),
                () -> assertNotNull(savedApprovalOutbox.getProcessedAt())
        );
    }

    @Test
    @DisplayName("rollback: skips duplicate rejection response gracefully when outbox message is already processed (idempotency)")
    void shouldSkipRollbackWhenApprovalOutboxMessageAlreadyProcessed() {
        RestaurantApprovalResponse duplicateRejection = buildApprovalResponse(OrderApprovalStatus.REJECTED, List.of("Rejected"));
        when(approvalOutboxHelper.getApprovalOutboxMessageBySagaIdAndSagaStatus(SAGA_ID, SagaStatus.PROCESSING))
                .thenReturn(Optional.empty());

        orderApprovalSaga.rollback(duplicateRejection);

        verifyNoInteractions(orderSagaHelper, orderDomainService, paymentOutboxHelper, orderDataMapper);
        verify(approvalOutboxHelper, never()).save(any());
    }

    private static RestaurantApprovalResponse buildApprovalResponse(OrderApprovalStatus status, List<String> failureMessages) {
        return RestaurantApprovalResponse.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(SAGA_ID.toString())
                .restaurantId(RESTAURANT_ID.toString())
                .orderId(ORDER_ID.toString())
                .createdAt(Instant.now())
                .orderApprovalStatus(status)
                .failureMessages(failureMessages)
                .build();
    }

    private static Order buildPaidOrder() {
        return Order.builder()
                .orderId(new OrderId(ORDER_ID))
                .customerId(new CustomerId(CUSTOMER_ID))
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .deliveryAddress(new StreetAddress(UUID.randomUUID(), "123 Main Street", "10001", "New York"))
                .price(new Money(PRICE))
                .items(List.of(OrderItem.builder()
                        .orderItemId(new OrderItemId(1L))
                        .product(new Product(new ProductId(UUID.randomUUID()), "Product 1", new Money(PRICE)))
                        .price(new Money(PRICE))
                        .quantity(1)
                        .subTotal(new Money(PRICE))
                        .build()))
                .trackingId(new TrackingId(UUID.randomUUID()))
                .orderStatus(OrderStatus.PAID)
                .failureMessages(new ArrayList<>())
                .build();
    }
}