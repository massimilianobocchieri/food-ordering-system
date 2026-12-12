package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.order.service.domain.entity.Order;
import com.food.ordering.system.order.service.domain.entity.OrderItem;
import com.food.ordering.system.order.service.domain.entity.Product;
import com.food.ordering.system.order.service.domain.entity.Restaurant;
import com.food.ordering.system.order.service.domain.event.OrderCancelledEvent;
import com.food.ordering.system.order.service.domain.event.OrderCreatedEvent;
import com.food.ordering.system.order.service.domain.event.OrderPaidEvent;
import com.food.ordering.system.order.service.domain.exception.OrderDomainException;
import com.food.ordering.system.order.service.domain.valueobject.OrderItemId;
import com.food.ordering.system.order.service.domain.valueobject.StreetAddress;
import com.food.ordering.system.order.service.domain.valueobject.TrackingId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderDomainServiceUseCaseTest {

    private static final CustomerId CUSTOMER_ID = new CustomerId(UUID.randomUUID());
    private static final RestaurantId RESTAURANT_ID = new RestaurantId(UUID.randomUUID());
    private static final ProductId PRODUCT_ID_1 = new ProductId(UUID.randomUUID());
    private static final ProductId PRODUCT_ID_2 = new ProductId(UUID.randomUUID());

    private static final String PRODUCT_1_NAME = "Product 1";
    private static final String PRODUCT_2_NAME = "Product 2";
    private static final Money PRODUCT_1_PRICE = new Money(new BigDecimal("20.00"));
    private static final Money PRODUCT_2_PRICE = new Money(new BigDecimal("40.00"));
    private static final Money VALID_TOTAL_PRICE = new Money(new BigDecimal("100.00"));

    private static final String STREET = "123 Main Street";
    private static final String POSTAL_CODE = "10001";
    private static final String CITY = "New York";

    private OrderDomainService orderDomainService;

    @BeforeEach
    void setUp() {
        orderDomainService = new OrderDomainServiceUseCase();
    }

    @Test
    @DisplayName("validateAndInitiateOrder: initializes order to PENDING, syncs product details and emits OrderCreatedEvent")
    void shouldValidateAndInitiateOrderWhenRestaurantIsActiveAndPricesMatch() {
        Restaurant activeRestaurant = buildRestaurant(true);
        Order order = buildNewOrder(VALID_TOTAL_PRICE, PRODUCT_1_PRICE);

        OrderCreatedEvent event = orderDomainService.validateAndInitiateOrder(order, activeRestaurant);

        assertNotNull(event);
        assertAll("OrderCreatedEvent and initialized Order state",
                () -> assertNotNull(event.getCreatedAt()),
                () -> assertSame(order, event.getOrder()),
                () -> assertNotNull(order.getId()),
                () -> assertNotNull(order.getTrackingId()),
                () -> assertEquals(OrderStatus.PENDING, order.getOrderStatus()),
                () -> assertEquals(PRODUCT_1_NAME, order.getItems().getFirst().getProduct().getName()),
                () -> assertEquals(PRODUCT_1_PRICE, order.getItems().getFirst().getProduct().getPrice()),
                () -> assertEquals(PRODUCT_2_NAME, order.getItems().get(1).getProduct().getName()),
                () -> assertEquals(PRODUCT_2_PRICE, order.getItems().get(1).getProduct().getPrice())
        );
    }

    @Test
    @DisplayName("validateAndInitiateOrder: rejects order when restaurant is inactive")
    void shouldThrowExceptionWhenRestaurantIsNotActive() {
        Restaurant inactiveRestaurant = buildRestaurant(false);
        Order order = buildNewOrder(VALID_TOTAL_PRICE, PRODUCT_1_PRICE);

        OrderDomainException exception = assertThrows(OrderDomainException.class,
                () -> orderDomainService.validateAndInitiateOrder(order, inactiveRestaurant));

        assertAll("Inactive restaurant exception details",
                () -> assertTrue(exception.getMessage().contains(RESTAURANT_ID.getValue().toString())),
                () -> assertTrue(exception.getMessage().contains("not active"))
        );
    }

    @Test
    @DisplayName("validateAndInitiateOrder: rejects order when product is missing from restaurant catalog")
    void shouldThrowExceptionWhenProductIsNotInRestaurantCatalog() {
        Restaurant activeRestaurant = buildRestaurant(true);
        Product unknownProduct = new Product(new ProductId(UUID.randomUUID()));
        Order orderWithUnknownProduct = Order.builder()
                .customerId(CUSTOMER_ID)
                .restaurantId(RESTAURANT_ID)
                .deliveryAddress(buildDeliveryAddress())
                .price(PRODUCT_1_PRICE)
                .items(List.of(OrderItem.builder()
                        .product(unknownProduct)
                        .price(PRODUCT_1_PRICE)
                        .quantity(1)
                        .subTotal(PRODUCT_1_PRICE)
                        .build()))
                .build();

        OrderDomainException exception = assertThrows(OrderDomainException.class,
                () -> orderDomainService.validateAndInitiateOrder(orderWithUnknownProduct, activeRestaurant));

        assertAll("Missing catalog product exception details",
                () -> assertTrue(exception.getMessage().contains(unknownProduct.getId().getValue().toString())),
                () -> assertTrue(exception.getMessage().contains(RESTAURANT_ID.getValue().toString()))
        );
    }

    @Test
    @DisplayName("validateAndInitiateOrder: rejects order when submitted item price mismatches confirmed catalog price")
    void shouldThrowExceptionWhenItemPriceMismatchesRestaurantCatalog() {
        Restaurant activeRestaurant = buildRestaurant(true);
        Money discountedWrongPrice = new Money(new BigDecimal("15.00"));
        Money mismatchedTotal = new Money(new BigDecimal("95.00"));
        Order orderWithWrongPrice = buildNewOrder(mismatchedTotal, discountedWrongPrice);

        assertThrows(OrderDomainException.class,
                () -> orderDomainService.validateAndInitiateOrder(orderWithWrongPrice, activeRestaurant));
    }

    @Test
    @DisplayName("payOrder: transitions PENDING order to PAID and emits OrderPaidEvent")
    void shouldPayOrderWhenOrderIsPending() {
        Order pendingOrder = buildExistingOrderWithStatus(OrderStatus.PENDING);

        OrderPaidEvent event = orderDomainService.payOrder(pendingOrder);

        assertNotNull(event);
        assertAll("OrderPaidEvent and PAID Order state",
                () -> assertNotNull(event.getCreatedAt()),
                () -> assertSame(pendingOrder, event.getOrder()),
                () -> assertEquals(OrderStatus.PAID, pendingOrder.getOrderStatus())
        );
    }

    @Test
    @DisplayName("payOrder: rejects transition when order is not in PENDING state")
    void shouldThrowExceptionWhenPayingNonPendingOrder() {
        Order paidOrder = buildExistingOrderWithStatus(OrderStatus.PAID);

        assertThrows(OrderDomainException.class, () -> orderDomainService.payOrder(paidOrder));
    }

    @Test
    @DisplayName("approveOrder: transitions PAID order to APPROVED")
    void shouldApproveOrderWhenOrderIsPaid() {
        Order paidOrder = buildExistingOrderWithStatus(OrderStatus.PAID);

        orderDomainService.approveOrder(paidOrder);

        assertEquals(OrderStatus.APPROVED, paidOrder.getOrderStatus());
    }

    @Test
    @DisplayName("approveOrder: rejects transition when order is not in PAID state")
    void shouldThrowExceptionWhenApprovingNonPaidOrder() {
        Order pendingOrder = buildExistingOrderWithStatus(OrderStatus.PENDING);

        assertThrows(OrderDomainException.class, () -> orderDomainService.approveOrder(pendingOrder));
    }

    @Test
    @DisplayName("cancelOrderPayment: transitions PAID order to CANCELLING, records failure reasons and emits OrderCancelledEvent")
    void shouldCancelOrderPaymentWhenOrderIsPaid() {
        Order paidOrder = buildExistingOrderWithStatus(OrderStatus.PAID);
        String failureReason = "Restaurant out of stock";

        OrderCancelledEvent event = orderDomainService.cancelOrderPayment(paidOrder, new ArrayList<>(List.of(failureReason)));

        assertNotNull(event);
        assertAll("OrderCancelledEvent and CANCELLING Order state",
                () -> assertNotNull(event.getCreatedAt()),
                () -> assertSame(paidOrder, event.getOrder()),
                () -> assertEquals(OrderStatus.CANCELLING, paidOrder.getOrderStatus()),
                () -> assertEquals(List.of(failureReason), paidOrder.getFailureMessages())
        );
    }

    @Test
    @DisplayName("cancelOrderPayment: rejects transition when order is not in PAID state")
    void shouldThrowExceptionWhenCancellingPaymentForNonPaidOrder() {
        Order pendingOrder = buildExistingOrderWithStatus(OrderStatus.PENDING);

        assertThrows(OrderDomainException.class,
                () -> orderDomainService.cancelOrderPayment(pendingOrder, List.of("Error")));
    }

    @Test
    @DisplayName("cancelOrder: transitions PENDING or CANCELLING order to CANCELLED and appends failure messages")
    void shouldCancelOrderWhenOrderIsPendingOrCancelling() {
        String paymentFailure = "Payment failed";
        String compensationFailure = "Compensation completed";

        Order pendingOrder = buildExistingOrderWithStatus(OrderStatus.PENDING);
        orderDomainService.cancelOrder(pendingOrder, new ArrayList<>(List.of(paymentFailure)));

        Order cancellingOrder = buildExistingOrderWithStatus(OrderStatus.CANCELLING);
        orderDomainService.cancelOrder(cancellingOrder, new ArrayList<>(List.of(compensationFailure)));

        assertAll("CANCELLED states from PENDING and CANCELLING",
                () -> assertEquals(OrderStatus.CANCELLED, pendingOrder.getOrderStatus()),
                () -> assertEquals(List.of(paymentFailure), pendingOrder.getFailureMessages()),
                () -> assertEquals(OrderStatus.CANCELLED, cancellingOrder.getOrderStatus()),
                () -> assertEquals(List.of(compensationFailure), cancellingOrder.getFailureMessages())
        );
    }

    @Test
    @DisplayName("cancelOrder: rejects cancellation when order is already APPROVED")
    void shouldThrowExceptionWhenCancellingApprovedOrder() {
        Order approvedOrder = buildExistingOrderWithStatus(OrderStatus.APPROVED);

        assertThrows(OrderDomainException.class,
                () -> orderDomainService.cancelOrder(approvedOrder, List.of("Too late")));
    }

    private Restaurant buildRestaurant(boolean active) {
        return Restaurant.builder()
                .restaurantId(RESTAURANT_ID)
                .active(active)
                .products(List.of(
                        new Product(PRODUCT_ID_1, PRODUCT_1_NAME, PRODUCT_1_PRICE),
                        new Product(PRODUCT_ID_2, PRODUCT_2_NAME, PRODUCT_2_PRICE)
                ))
                .build();
    }

    private Order buildNewOrder(Money total, Money item1Price) {
        return Order.builder()
                .customerId(CUSTOMER_ID)
                .restaurantId(RESTAURANT_ID)
                .deliveryAddress(buildDeliveryAddress())
                .price(total)
                .items(List.of(
                        OrderItem.builder()
                                .product(new Product(PRODUCT_ID_1))
                                .price(item1Price)
                                .quantity(1)
                                .subTotal(item1Price)
                                .build(),
                        OrderItem.builder()
                                .product(new Product(PRODUCT_ID_2))
                                .price(OrderDomainServiceUseCaseTest.PRODUCT_2_PRICE)
                                .quantity(2)
                                .subTotal(OrderDomainServiceUseCaseTest.PRODUCT_2_PRICE.multiply(2))
                                .build()
                ))
                .build();
    }

    private Order buildExistingOrderWithStatus(OrderStatus status) {
        return Order.builder()
                .orderId(new OrderId(UUID.randomUUID()))
                .customerId(CUSTOMER_ID)
                .restaurantId(RESTAURANT_ID)
                .deliveryAddress(buildDeliveryAddress())
                .price(VALID_TOTAL_PRICE)
                .items(List.of(
                        OrderItem.builder()
                                .orderItemId(new OrderItemId(1L))
                                .product(new Product(PRODUCT_ID_1, PRODUCT_1_NAME, PRODUCT_1_PRICE))
                                .price(PRODUCT_1_PRICE)
                                .quantity(1)
                                .subTotal(PRODUCT_1_PRICE)
                                .build(),
                        OrderItem.builder()
                                .orderItemId(new OrderItemId(2L))
                                .product(new Product(PRODUCT_ID_2, PRODUCT_2_NAME, PRODUCT_2_PRICE))
                                .price(PRODUCT_2_PRICE)
                                .quantity(2)
                                .subTotal(PRODUCT_2_PRICE.multiply(2))
                                .build()
                ))
                .trackingId(new TrackingId(UUID.randomUUID()))
                .orderStatus(status)
                .failureMessages(new ArrayList<>())
                .build();
    }

    private StreetAddress buildDeliveryAddress() {
        return new StreetAddress(UUID.randomUUID(), STREET, POSTAL_CODE, CITY);
    }
}