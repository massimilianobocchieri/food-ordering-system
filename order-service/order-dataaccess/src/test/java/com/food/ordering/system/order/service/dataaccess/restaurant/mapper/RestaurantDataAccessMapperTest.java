package com.food.ordering.system.order.service.dataaccess.restaurant.mapper;

import com.food.ordering.system.dataaccess.restaurant.entity.RestaurantEntity;
import com.food.ordering.system.dataaccess.restaurant.exception.RestaurantDataAccessException;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.ProductId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import com.food.ordering.system.order.service.domain.entity.Product;
import com.food.ordering.system.order.service.domain.entity.Restaurant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RestaurantDataAccessMapperTest {

    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID_1 = UUID.randomUUID();
    private static final UUID PRODUCT_ID_2 = UUID.randomUUID();

    private RestaurantDataAccessMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new RestaurantDataAccessMapper();
    }

    @Test
    @DisplayName("Extracts product UUIDs from Restaurant domain aggregate")
    void shouldExtractProductIdsFromRestaurant() {
        Restaurant restaurant = Restaurant.builder()
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .products(List.of(
                        new Product(new ProductId(PRODUCT_ID_1)),
                        new Product(new ProductId(PRODUCT_ID_2))
                ))
                .active(true)
                .build();

        List<UUID> productIds = mapper.restaurantToRestaurantProducts(restaurant);

        assertEquals(List.of(PRODUCT_ID_1, PRODUCT_ID_2), productIds);
    }

    @Test
    @DisplayName("Maps list of RestaurantEntity rows to Restaurant aggregate with all products")
    void shouldMapRestaurantEntitiesToRestaurant() {
        List<RestaurantEntity> entities = List.of(
                RestaurantEntity.builder()
                        .restaurantId(RESTAURANT_ID)
                        .productId(PRODUCT_ID_1)
                        .restaurantName("Pizzeria Roma")
                        .restaurantActive(true)
                        .productName("Margherita")
                        .productPrice(new BigDecimal("8.50"))
                        .productAvailable(true)
                        .build(),
                RestaurantEntity.builder()
                        .restaurantId(RESTAURANT_ID)
                        .productId(PRODUCT_ID_2)
                        .restaurantName("Pizzeria Roma")
                        .restaurantActive(true)
                        .productName("Marinara")
                        .productPrice(new BigDecimal("7.00"))
                        .productAvailable(true)
                        .build()
        );

        Restaurant restaurant = mapper.restaurantEntityToRestaurant(entities);

        assertEquals(new RestaurantId(RESTAURANT_ID), restaurant.getId());
        assertTrue(restaurant.isActive());
        assertEquals(2, restaurant.getProducts().size());
        assertEquals(new ProductId(PRODUCT_ID_1), restaurant.getProducts().getFirst().getId());
        assertEquals("Margherita", restaurant.getProducts().get(0).getName());
        assertEquals(new Money(new BigDecimal("8.50")), restaurant.getProducts().get(0).getPrice());
        assertEquals(new ProductId(PRODUCT_ID_2), restaurant.getProducts().get(1).getId());
    }

    @Test
    @DisplayName("Throws RestaurantDataAccessException when entity list is empty")
    void shouldThrowExceptionWhenEntityListIsEmpty() {
        assertThrows(RestaurantDataAccessException.class,
                () -> mapper.restaurantEntityToRestaurant(List.of()));
    }

    @Test
    @DisplayName("Throws RestaurantDataAccessException when entity list is null")
    void shouldThrowExceptionWhenEntityListIsNull() {

        assertThrows(RestaurantDataAccessException.class,
                () -> mapper.restaurantEntityToRestaurant(null));
    }
}