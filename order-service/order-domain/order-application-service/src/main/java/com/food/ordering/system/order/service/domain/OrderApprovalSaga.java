package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.valueobject.OrderStatus;
import com.food.ordering.system.order.service.domain.dto.message.RestaurantApprovalResponse;
import com.food.ordering.system.order.service.domain.entity.Order;
import com.food.ordering.system.order.service.domain.event.OrderCancelledEvent;
import com.food.ordering.system.order.service.domain.exception.OrderDomainException;
import com.food.ordering.system.order.service.domain.mapper.OrderDataMapper;
import com.food.ordering.system.order.service.domain.outbox.model.approval.OrderApprovalOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.model.payment.OrderPaymentOutboxMessage;
import com.food.ordering.system.order.service.domain.outbox.scheduler.approval.ApprovalOutboxHelper;
import com.food.ordering.system.order.service.domain.outbox.scheduler.payment.PaymentOutboxHelper;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.saga.SagaStep;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

import static com.food.ordering.system.domain.DomainConstants.UTC;

@Slf4j
@Component
public class OrderApprovalSaga implements SagaStep<RestaurantApprovalResponse> {

    private final OrderDomainService orderDomainService;
    private final OrderSagaHelper orderSagaHelper;
    private final PaymentOutboxHelper paymentOutboxHelper;
    private final ApprovalOutboxHelper approvalOutboxHelper;
    private final OrderDataMapper orderDataMapper;

    public OrderApprovalSaga(OrderDomainService orderDomainService,
                             OrderSagaHelper orderSagaHelper,
                             PaymentOutboxHelper paymentOutboxHelper,
                             ApprovalOutboxHelper approvalOutboxHelper,
                             OrderDataMapper orderDataMapper) {
        this.orderDomainService = orderDomainService;
        this.orderSagaHelper = orderSagaHelper;
        this.paymentOutboxHelper = paymentOutboxHelper;
        this.approvalOutboxHelper = approvalOutboxHelper;
        this.orderDataMapper = orderDataMapper;
    }

    @Override
    @Transactional
    public void process(RestaurantApprovalResponse restaurantApprovalResponse) {
        approvalOutboxHelper
                .getApprovalOutboxMessageBySagaIdAndSagaStatus(
                        UUID.fromString(restaurantApprovalResponse.getSagaId()),
                        SagaStatus.PROCESSING)
                .ifPresentOrElse(orderApprovalOutboxMessage -> {
                            Order order = approveOrder(restaurantApprovalResponse);
                            SagaStatus sagaStatus = orderSagaHelper.orderStatusToSagaStatus(order.getOrderStatus());

                            approvalOutboxHelper.save(getUpdatedApprovalOutboxMessage(
                                    orderApprovalOutboxMessage,
                                    order.getOrderStatus(),
                                    sagaStatus
                            ));

                            paymentOutboxHelper.save(getUpdatedPaymentOutboxMessage(
                                    restaurantApprovalResponse.getSagaId(),
                                    order.getOrderStatus(),
                                    sagaStatus
                            ));
                            log.info("Order with id: {} is approved", order.getId().getValue());
                        },
                        //idempotency check, if message not present coz probably duplicated, we skip processing gracefully
                        () -> log.info("An outbox message with saga id: {} is already processed!",
                                restaurantApprovalResponse.getSagaId())
                );
    }

    @Override
    @Transactional
    public void rollback(RestaurantApprovalResponse restaurantApprovalResponse) {
        approvalOutboxHelper.getApprovalOutboxMessageBySagaIdAndSagaStatus(
                        UUID.fromString(restaurantApprovalResponse.getSagaId()),
                        SagaStatus.PROCESSING)
                .ifPresentOrElse(orderApprovalOutboxMessage -> {
                            OrderCancelledEvent domainEvent = rollbackOrder(restaurantApprovalResponse);
                            SagaStatus sagaStatus = orderSagaHelper.orderStatusToSagaStatus(
                                    domainEvent.getOrder().getOrderStatus());

                            approvalOutboxHelper.save(getUpdatedApprovalOutboxMessage(
                                    orderApprovalOutboxMessage,
                                    orderApprovalOutboxMessage.getOrderStatus(),
                                    sagaStatus
                            ));

                            paymentOutboxHelper.savePaymentOutboxMessage(
                                    orderDataMapper.orderCancelledEventToOrderPaymentOutboxPayload(domainEvent),
                                    domainEvent.getOrder().getOrderStatus(),
                                    sagaStatus,
                                    OutboxStatus.STARTED,
                                    UUID.fromString(restaurantApprovalResponse.getSagaId())
                            );
                            log.info("Order with id: {} is cancelled", domainEvent.getOrder().getId().getValue());
                        },
                        //idempotency check, if message not present coz probably duplicated, we skip processing gracefully
                        () -> log.info("An outbox message with saga id: {} is already processed!",
                                restaurantApprovalResponse.getSagaId()));


    }

    private Order approveOrder(RestaurantApprovalResponse restaurantApprovalResponse) {
        log.info("Approving order with id: {}", restaurantApprovalResponse.getOrderId());
        Order order = orderSagaHelper.findOrder(restaurantApprovalResponse.getOrderId());
        orderDomainService.approveOrder(order);
        orderSagaHelper.saveOrder(order);
        return order;
    }

    private OrderCancelledEvent rollbackOrder(RestaurantApprovalResponse restaurantApprovalResponse) {
        log.info("Cancelling order with id: {}", restaurantApprovalResponse.getOrderId());
        Order order = orderSagaHelper.findOrder(restaurantApprovalResponse.getOrderId());
        OrderCancelledEvent domainEvent = orderDomainService.cancelOrderPayment(order,
                restaurantApprovalResponse.getFailureMessages()
        );
        orderSagaHelper.saveOrder(order);
        return domainEvent;
    }

    private OrderApprovalOutboxMessage getUpdatedApprovalOutboxMessage(
            OrderApprovalOutboxMessage orderApprovalOutboxMessage,
            OrderStatus orderStatus,
            SagaStatus sagaStatus) {

        orderApprovalOutboxMessage.setProcessedAt(ZonedDateTime.now(ZoneId.of(UTC)));
        orderApprovalOutboxMessage.setOrderStatus(orderStatus);
        orderApprovalOutboxMessage.setSagaStatus(sagaStatus);
        return orderApprovalOutboxMessage;
    }

    private OrderPaymentOutboxMessage getUpdatedPaymentOutboxMessage(
            String sagaId,
            OrderStatus orderStatus,
            SagaStatus sagaStatus) {
        return paymentOutboxHelper.getPaymentOutboxMessageBySagaIdAndSagaStatus(
                UUID.fromString(sagaId),
                SagaStatus.PROCESSING
        ).map(orderPaymentOutboxMessage -> {
                    orderPaymentOutboxMessage.setProcessedAt(ZonedDateTime.now(ZoneId.of(UTC)));
                    orderPaymentOutboxMessage.setOrderStatus(orderStatus);
                    orderPaymentOutboxMessage.setSagaStatus(sagaStatus);
                    return orderPaymentOutboxMessage;
                }
        ).orElseThrow(() -> new OrderDomainException("Payment outbox message cannot be found in " +
                SagaStatus.PROCESSING.name() + " state"));
    }
}
