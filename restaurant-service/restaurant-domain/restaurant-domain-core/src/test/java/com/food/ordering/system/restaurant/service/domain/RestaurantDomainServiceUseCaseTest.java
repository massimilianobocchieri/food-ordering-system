package com.food.ordering.system.restaurant.service.domain;

import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.restaurant.service.domain.entity.OrderDetail;
import com.food.ordering.system.restaurant.service.domain.entity.Product;
import com.food.ordering.system.restaurant.service.domain.entity.Restaurant;
import com.food.ordering.system.restaurant.service.domain.event.OrderApprovalEvent;
import com.food.ordering.system.restaurant.service.domain.event.OrderApprovedEvent;
import com.food.ordering.system.restaurant.service.domain.event.OrderRejectedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RestaurantDomainServiceUseCaseTest {

    public static final int PRODUCT_QUANTITY = 2;
    private RestaurantDomainServiceUseCase restaurantDomainService;

    private static final RestaurantId RESTAURANT_ID = new RestaurantId(UUID.randomUUID());
    private static final OrderId ORDER_ID = new OrderId(UUID.randomUUID());
    private static final ProductId PRODUCT_ID = new ProductId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        restaurantDomainService = new RestaurantDomainServiceUseCase();
    }

    @Test
    void validateOrderApprovesOrderWhenPaidProductsAvailableAndTotalMatches() {
        Restaurant restaurant = buildRestaurant(
                OrderStatus.PAID,
                new Money(new BigDecimal("50.00")),
                List.of(buildProduct(new BigDecimal("25.00"), true))
        );
        List<String> failureMessages = new ArrayList<>();

        OrderApprovalEvent event = restaurantDomainService.validateOrder(restaurant, failureMessages);

        assertInstanceOf(OrderApprovedEvent.class, event);
        assertTrue(failureMessages.isEmpty());
        assertNotNull(restaurant.getOrderApproval());
        assertEquals(OrderApprovalStatus.APPROVED, restaurant.getOrderApproval().getApprovalStatus());
    }

    @Test
    void validateOrderRejectsOrderWhenOrderStatusIsNotPaid() {
        Restaurant restaurant = buildRestaurant(
                OrderStatus.PENDING,
                new Money(new BigDecimal("50.00")),
                List.of(buildProduct(new BigDecimal("25.00"), true))
        );
        List<String> failureMessages = new ArrayList<>();

        OrderApprovalEvent event = restaurantDomainService.validateOrder(restaurant, failureMessages);

        assertInstanceOf(OrderRejectedEvent.class, event);
        assertEquals(OrderApprovalStatus.REJECTED, restaurant.getOrderApproval().getApprovalStatus());
        assertTrue(failureMessages.getFirst().contains("Payment is not completed"));
    }

    @Test
    void validateOrderRejectsOrderWhenProductIsNotAvailable() {
        Restaurant restaurant = buildRestaurant(
                OrderStatus.PAID,
                new Money(new BigDecimal("50.00")),
                List.of(buildProduct(new BigDecimal("25.00"), false))
        );
        List<String> failureMessages = new ArrayList<>();

        OrderApprovalEvent event = restaurantDomainService.validateOrder(restaurant, failureMessages);

        assertInstanceOf(OrderRejectedEvent.class, event);
        assertEquals(OrderApprovalStatus.REJECTED, restaurant.getOrderApproval().getApprovalStatus());
        assertTrue(failureMessages.getFirst().contains("is not available"));
    }

    @Test
    void validateOrderRejectsOrderWhenTotalAmountDoesNotMatchProductsSum() {
        Restaurant restaurant = buildRestaurant(
                OrderStatus.PAID,
                new Money(new BigDecimal("99.00")),
                List.of(buildProduct(new BigDecimal("25.00"), true))
        );
        List<String> failureMessages = new ArrayList<>();

        OrderApprovalEvent event = restaurantDomainService.validateOrder(restaurant, failureMessages);

        assertInstanceOf(OrderRejectedEvent.class, event);
        assertEquals(OrderApprovalStatus.REJECTED, restaurant.getOrderApproval().getApprovalStatus());
        assertTrue(failureMessages.getFirst().contains("Price total is not correct"));
    }

    private static Restaurant buildRestaurant(OrderStatus status, Money totalAmount, List<Product> products) {
        return Restaurant.builder()
                .restaurantId(RESTAURANT_ID)
                .active(true)
                .orderDetail(OrderDetail.builder()
                        .orderId(ORDER_ID)
                        .orderStatus(status)
                        .totalAmount(totalAmount)
                        .products(products)
                        .build())
                .build();
    }

    private static Product buildProduct(BigDecimal price, boolean available) {
        return Product.builder()
                .productId(PRODUCT_ID)
                .name("Pizza Margherita")
                .price(new Money(price))
                .quantity(PRODUCT_QUANTITY)
                .available(available)
                .build();
    }
}