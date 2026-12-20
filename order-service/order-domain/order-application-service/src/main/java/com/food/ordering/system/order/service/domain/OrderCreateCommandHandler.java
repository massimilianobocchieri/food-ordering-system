package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.valueobject.OrderPreferences;
import com.food.ordering.system.order.service.domain.dto.create.CreateOrderCommand;
import com.food.ordering.system.order.service.domain.dto.create.CreateOrderResponse;
import com.food.ordering.system.order.service.domain.entity.Order;
import com.food.ordering.system.order.service.domain.event.OrderCreatedEvent;
import com.food.ordering.system.order.service.domain.mapper.OrderDataMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OrderCreateCommandHandler {

    private final OrderNotesInterpretationHelper orderNotesInterpretationHelper;
    private final OrderCreateHelper orderCreateHelper;
    private final OrderDataMapper orderDataMapper;

    public OrderCreateCommandHandler(OrderNotesInterpretationHelper orderNotesInterpretationHelper,
                                     OrderCreateHelper orderCreateHelper,
                                     OrderDataMapper orderDataMapper) {
        this.orderNotesInterpretationHelper = orderNotesInterpretationHelper;
        this.orderCreateHelper = orderCreateHelper;
        this.orderDataMapper = orderDataMapper;
    }

    public CreateOrderResponse createOrder(CreateOrderCommand createOrderCommand) {
        OrderPreferences orderPreferences = orderNotesInterpretationHelper.interpret(createOrderCommand.getOrderNotes());
        OrderCreatedEvent orderCreatedEvent =
                orderCreateHelper.persistOrderAndPaymentOutbox(createOrderCommand, orderPreferences);
        Order orderCreated = orderCreatedEvent.getOrder();
        log.info("Returning CreateOrderResponse with order id: {}", orderCreated.getId().getValue());
        return orderDataMapper.orderToCreateOrderResponse(orderCreated, "Order created successfully");
    }
}
