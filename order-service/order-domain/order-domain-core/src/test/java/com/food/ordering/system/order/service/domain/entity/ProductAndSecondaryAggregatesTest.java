package com.food.ordering.system.order.service.domain.entity;

import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.ProductId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProductAndSecondaryAggregatesTest {

    private static final String PRODUCT_NAME = "Margherita Pizza";
    private static final Money PRODUCT_PRICE = new Money(new BigDecimal("12.50"));
    private static final String DESSERT_NAME = "Tiramisu";
    private static final Money DESSERT_PRICE = new Money(new BigDecimal("6.00"));

    private static final String USERNAME = "jdoe";
    private static final String FIRST_NAME = "John";
    private static final String LAST_NAME = "Doe";

    @Test
    @DisplayName("Product updates name and price when confirmed by restaurant catalog")
    void shouldUpdateProductWithConfirmedNameAndPrice() {
        ProductId productId = new ProductId(UUID.randomUUID());
        Product product = new Product(productId);

        product.updateWithConfirmedNameAndPrice(PRODUCT_NAME, PRODUCT_PRICE);

        assertAll("Updated product state",
                () -> assertEquals(productId, product.getId()),
                () -> assertEquals(PRODUCT_NAME, product.getName()),
                () -> assertEquals(PRODUCT_PRICE, product.getPrice())
        );
    }

    @Test
    @DisplayName("Product rejects null id, name or price")
    void shouldRejectNullValuesInProduct() {
        ProductId productId = new ProductId(UUID.randomUUID());
        Product product = new Product(productId);

        assertAll("Product null-safety invariants",
                () -> assertThrows(NullPointerException.class, () -> new Product(null)),
                () -> assertThrows(NullPointerException.class, () -> new Product(null, PRODUCT_NAME, PRODUCT_PRICE)),
                () -> assertThrows(NullPointerException.class, () -> product.updateWithConfirmedNameAndPrice(null, PRODUCT_PRICE)),
                () -> assertThrows(NullPointerException.class, () -> product.updateWithConfirmedNameAndPrice(PRODUCT_NAME, null))
        );
    }

    @Test
    @DisplayName("Restaurant aggregate preserves id, active flag and product catalog")
    void shouldBuildRestaurantAggregate() {
        RestaurantId restaurantId = new RestaurantId(UUID.randomUUID());
        Product product = new Product(new ProductId(UUID.randomUUID()), DESSERT_NAME, DESSERT_PRICE);

        Restaurant restaurant = Restaurant.builder()
                .restaurantId(restaurantId)
                .active(true)
                .products(List.of(product))
                .build();

        assertAll("Restaurant aggregate state",
                () -> assertEquals(restaurantId, restaurant.getId()),
                () -> assertTrue(restaurant.isActive()),
                () -> assertEquals(List.of(product), restaurant.getProducts())
        );
    }

    @Test
    @DisplayName("Restaurant rejects null id or null products list")
    void shouldRejectNullValuesInRestaurantBuilder() {
        RestaurantId restaurantId = new RestaurantId(UUID.randomUUID());

        assertAll("Restaurant builder null-safety invariants",
                () -> assertThrows(NullPointerException.class, () -> Restaurant.builder()
                        .restaurantId(null)
                        .active(true)
                        .products(List.of())
                        .build()),
                () -> assertThrows(NullPointerException.class, () -> Restaurant.builder()
                        .restaurantId(restaurantId)
                        .active(true)
                        .products(null)
                        .build())
        );
    }

    @Test
    @DisplayName("Customer aggregate initializes with full profile or id only")
    void shouldInitializeCustomerAggregate() {
        CustomerId customerId = new CustomerId(UUID.randomUUID());

        Customer fullCustomer = new Customer(customerId, USERNAME, FIRST_NAME, LAST_NAME);
        Customer idOnlyCustomer = new Customer(customerId);

        assertAll("Customer aggregate state",
                () -> assertEquals(customerId, fullCustomer.getId()),
                () -> assertEquals(USERNAME, fullCustomer.getUsername()),
                () -> assertEquals(FIRST_NAME, fullCustomer.getFirstName()),
                () -> assertEquals(LAST_NAME, fullCustomer.getLastName()),
                () -> assertEquals(customerId, idOnlyCustomer.getId())
        );
    }

    @Test
    @DisplayName("Customer rejects null CustomerId or null profile fields")
    void shouldRejectNullCustomerFields() {
        CustomerId customerId = new CustomerId(UUID.randomUUID());

        assertAll("Customer null-safety invariants",
                () -> assertThrows(NullPointerException.class, () -> new Customer(null)),
                () -> assertThrows(NullPointerException.class, () -> new Customer(null, USERNAME, FIRST_NAME, LAST_NAME)),
                () -> assertThrows(NullPointerException.class, () -> new Customer(customerId, null, FIRST_NAME, LAST_NAME)),
                () -> assertThrows(NullPointerException.class, () -> new Customer(customerId, USERNAME, null, LAST_NAME)),
                () -> assertThrows(NullPointerException.class, () -> new Customer(customerId, USERNAME, FIRST_NAME, null))
        );
    }
}