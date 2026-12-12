package com.food.ordering.system.order.service.domain.entity;

import com.food.ordering.system.domain.exception.DomainValidationException;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.ProductId;
import com.food.ordering.system.order.service.domain.valueobject.OrderItemId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderItemTest {

    private static final ProductId PRODUCT_ID = new ProductId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final Money UNIT_PRICE = new Money(new BigDecimal("12.50"));
    private static final Product VALID_PRODUCT = new Product(PRODUCT_ID, "Margherita", UNIT_PRICE);

    @Test
    void shouldRejectInvalidArgumentsOnBuild() {
        assertAll(
                () -> assertThrows(DomainValidationException.class, () -> validBuilder().product(null).build()),
                () -> assertThrows(DomainValidationException.class, () -> validBuilder().quantity(0).build()),
                () -> assertThrows(DomainValidationException.class, () -> validBuilder().quantity(-2).build()),
                () -> assertThrows(DomainValidationException.class, () -> validBuilder().price(null).build()),
                () -> assertThrows(DomainValidationException.class, () -> validBuilder().subTotal(null).build())
        );
    }

    @Test
    void shouldReturnTrueWhenItemPriceMatchesProductAndSubTotal() {
        OrderItem item = validBuilder().build();

        assertTrue(item.isPriceValid());
    }

    @Test
    void shouldReturnFalseWhenItemPriceOrSubTotalIsInconsistent() {
        OrderItem zeroPriceItem = validBuilder()
                .product(new Product(PRODUCT_ID, "Free Water", Money.ZERO))
                .price(Money.ZERO)
                .subTotal(Money.ZERO)
                .build();
        OrderItem mismatchedProductPriceItem = validBuilder()
                .price(new Money(new BigDecimal("10.00")))
                .subTotal(new Money(new BigDecimal("20.00")))
                .build();
        OrderItem mismatchedSubTotalItem = validBuilder()
                .subTotal(new Money(new BigDecimal("24.00")))
                .build();

        assertAll(
                () -> assertFalse(zeroPriceItem.isPriceValid()),
                () -> assertFalse(mismatchedProductPriceItem.isPriceValid()),
                () -> assertFalse(mismatchedSubTotalItem.isPriceValid())
        );
    }

    @Test
    void shouldInitializeOrderIdAndOrderItemId() {
        OrderItem item = validBuilder().build();
        OrderId orderId = new OrderId(UUID.randomUUID());
        OrderItemId orderItemId = new OrderItemId(1L);

        item.initializeOrderItem(orderId, orderItemId);

        assertAll(
                () -> assertEquals(orderId, item.getOrderId()),
                () -> assertEquals(orderItemId, item.getId())
        );
    }

    @Test
    void shouldRejectNullIdsOnInitialization() {
        OrderItem item = validBuilder().build();
        OrderId orderId = new OrderId(UUID.randomUUID());
        OrderItemId orderItemId = new OrderItemId(1L);

        assertAll(
                () -> assertThrows(DomainValidationException.class, () -> item.initializeOrderItem(null, orderItemId)),
                () -> assertThrows(DomainValidationException.class, () -> item.initializeOrderItem(orderId, null))
        );
    }

    private static OrderItem.Builder validBuilder() {
        return OrderItem.builder()
                .product(VALID_PRODUCT)
                .quantity(2)
                .price(UNIT_PRICE)
                .subTotal(new Money(new BigDecimal("25.00")));
    }
}