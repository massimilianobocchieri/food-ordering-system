package com.food.ordering.system.order.service.dataaccess.order.mapper;

import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderAddressEntity;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderEntity;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderItemEntity;
import com.food.ordering.system.order.service.domain.entity.Order;
import com.food.ordering.system.order.service.domain.entity.OrderItem;
import com.food.ordering.system.order.service.domain.entity.Product;
import com.food.ordering.system.order.service.domain.valueobject.OrderItemId;
import com.food.ordering.system.order.service.domain.valueobject.StreetAddress;
import com.food.ordering.system.order.service.domain.valueobject.TrackingId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static com.food.ordering.system.order.service.domain.entity.Order.FAILURE_MESSAGE_DELIMITER;
import static org.junit.jupiter.api.Assertions.*;

class OrderDataAccessMapperTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final UUID TRACKING_ID = UUID.randomUUID();
    private static final UUID ADDRESS_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final long ORDER_ITEM_ID = 1L;

    private OrderDataAccessMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new OrderDataAccessMapper();
    }

    @Test
    @DisplayName("Maps Order domain aggregate to OrderEntity with bidirectional JPA back-references")
    void shouldMapOrderToOrderEntityWithBackReferences() {
        OrderPreferences preferences = buildSamplePreferences();
        Order order = Order.builder()
                .orderId(new OrderId(ORDER_ID))
                .customerId(new CustomerId(CUSTOMER_ID))
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .trackingId(new TrackingId(TRACKING_ID))
                .deliveryAddress(new StreetAddress(ADDRESS_ID, "123 Main St", "10001", "New York"))
                .price(new Money(new BigDecimal("40.00")))
                .items(List.of(OrderItem.builder()
                        .orderItemId(new OrderItemId(ORDER_ITEM_ID))
                        .product(new Product(new ProductId(PRODUCT_ID)))
                        .price(new Money(new BigDecimal("20.00")))
                        .quantity(2)
                        .subTotal(new Money(new BigDecimal("40.00")))
                        .build()))
                .orderStatus(OrderStatus.CANCELLING)
                .orderPreferences(preferences)
                .failureMessages(List.of("Insufficient credit", "Payment declined"))
                .build();

        OrderEntity entity = mapper.orderToOrderEntity(order);

        assertEquals(ORDER_ID, entity.getId());
        assertEquals(CUSTOMER_ID, entity.getCustomerId());
        assertEquals(RESTAURANT_ID, entity.getRestaurantId());
        assertEquals(TRACKING_ID, entity.getTrackingId());
        assertEquals(new BigDecimal("40.00"), entity.getPrice());
        assertEquals(OrderStatus.CANCELLING, entity.getOrderStatus());
        assertEquals(preferences, entity.getOrderPreferences());
        assertEquals("Insufficient credit" + FAILURE_MESSAGE_DELIMITER + "Payment declined", entity.getFailureMessages());

        assertNotNull(entity.getAddress());
        assertEquals(ADDRESS_ID, entity.getAddress().getId());
        assertEquals("123 Main St", entity.getAddress().getStreet());
        assertEquals("10001", entity.getAddress().getPostalCode());
        assertEquals("New York", entity.getAddress().getCity());
        assertSame(entity, entity.getAddress().getOrder());

        assertEquals(1, entity.getItems().size());
        OrderItemEntity itemEntity = entity.getItems().getFirst();
        assertEquals(ORDER_ITEM_ID, itemEntity.getId());
        assertEquals(PRODUCT_ID, itemEntity.getProductId());
        assertEquals(new BigDecimal("20.00"), itemEntity.getPrice());
        assertEquals(2, itemEntity.getQuantity());
        assertEquals(new BigDecimal("40.00"), itemEntity.getSubTotal());
        assertSame(entity, itemEntity.getOrder());
    }

    @Test
    @DisplayName("Maps OrderEntity to Order domain aggregate splitting failureMessages")
    void shouldMapOrderEntityToOrder() {
        OrderPreferences preferences = buildSamplePreferences();
        OrderEntity entity = OrderEntity.builder()
                .id(ORDER_ID)
                .customerId(CUSTOMER_ID)
                .restaurantId(RESTAURANT_ID)
                .trackingId(TRACKING_ID)
                .address(OrderAddressEntity.builder()
                        .id(ADDRESS_ID)
                        .street("123 Main St")
                        .postalCode("10001")
                        .city("New York")
                        .build())
                .price(new BigDecimal("40.00"))
                .items(List.of(OrderItemEntity.builder()
                        .id(ORDER_ITEM_ID)
                        .productId(PRODUCT_ID)
                        .price(new BigDecimal("20.00"))
                        .quantity(2)
                        .subTotal(new BigDecimal("40.00"))
                        .build()))
                .orderStatus(OrderStatus.PAID)
                .orderPreferences(preferences)
                .failureMessages("Msg 1" + FAILURE_MESSAGE_DELIMITER + "Msg 2")
                .build();

        Order order = mapper.orderEntityToOrder(entity);

        assertEquals(new OrderId(ORDER_ID), order.getId());
        assertEquals(new CustomerId(CUSTOMER_ID), order.getCustomerId());
        assertEquals(new RestaurantId(RESTAURANT_ID), order.getRestaurantId());
        assertEquals(new TrackingId(TRACKING_ID), order.getTrackingId());
        assertEquals(new Money(new BigDecimal("40.00")), order.getPrice());
        assertEquals(OrderStatus.PAID, order.getOrderStatus());
        assertEquals(preferences, order.getOrderPreferences());
        assertEquals(List.of("Msg 1", "Msg 2"), order.getFailureMessages());
        assertEquals(1, order.getItems().size());
        assertEquals(new OrderItemId(ORDER_ITEM_ID), order.getItems().getFirst().getId());
    }

    @Test
    @DisplayName("Handles null and empty failureMessages on OrderEntity without throwing NullPointerException")
    void shouldHandleNullAndEmptyFailureMessages() {
        OrderEntity withNullFailures = buildMinimalEntity(null);
        OrderEntity withEmptyFailures = buildMinimalEntity("");

        Order orderFromNull = mapper.orderEntityToOrder(withNullFailures);
        Order orderFromEmpty = mapper.orderEntityToOrder(withEmptyFailures);

        assertNotNull(orderFromNull.getFailureMessages());
        assertTrue(orderFromNull.getFailureMessages().isEmpty());
        assertNotNull(orderFromEmpty.getFailureMessages());
        assertTrue(orderFromEmpty.getFailureMessages().isEmpty());
    }

    private static OrderPreferences buildSamplePreferences() {
        return OrderPreferences.builder()
                .removeIngredients(List.of("Olives"))
                .addIngredients(List.of("Extra cheese"))
                .spiceLevel(SpiceLevel.values()[0])
                .specialInstructions("Cut into slices")
                .deliveryInstructions("Ring doorbell")
                .build();
    }

    private static OrderEntity buildMinimalEntity(String failureMessages) {
        return OrderEntity.builder()
                .id(ORDER_ID)
                .customerId(CUSTOMER_ID)
                .restaurantId(RESTAURANT_ID)
                .trackingId(TRACKING_ID)
                .address(OrderAddressEntity.builder()
                        .id(ADDRESS_ID)
                        .street("123 Main St")
                        .postalCode("10001")
                        .city("New York")
                        .build())
                .price(new BigDecimal("10.00"))
                .items(List.of(OrderItemEntity.builder()
                        .id(ORDER_ITEM_ID)
                        .productId(PRODUCT_ID)
                        .price(new BigDecimal("10.00"))
                        .quantity(1)
                        .subTotal(new BigDecimal("10.00"))
                        .build()))
                .orderStatus(OrderStatus.PENDING)
                .failureMessages(failureMessages)
                .build();
    }
}