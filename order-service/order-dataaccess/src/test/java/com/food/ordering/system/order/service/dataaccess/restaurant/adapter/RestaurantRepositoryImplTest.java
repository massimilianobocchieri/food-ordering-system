package com.food.ordering.system.order.service.dataaccess.restaurant.adapter;

import com.food.ordering.system.dataaccess.restaurant.entity.RestaurantEntity;
import com.food.ordering.system.dataaccess.restaurant.repository.RestaurantJpaRepository;
import com.food.ordering.system.domain.valueobject.ProductId;
import com.food.ordering.system.domain.valueobject.RestaurantId;
import com.food.ordering.system.order.service.dataaccess.restaurant.mapper.RestaurantDataAccessMapper;
import com.food.ordering.system.order.service.domain.entity.Product;
import com.food.ordering.system.order.service.domain.entity.Restaurant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RestaurantRepositoryImplTest {

    private static final UUID RESTAURANT_UUID = UUID.randomUUID();
    private static final UUID PRODUCT_UUID = UUID.randomUUID();

    @Mock
    private RestaurantJpaRepository restaurantJpaRepository;

    @Mock
    private RestaurantDataAccessMapper restaurantDataAccessMapper;

    private RestaurantRepositoryImpl restaurantRepository;

    @BeforeEach
    void setUp() {
        restaurantRepository = new RestaurantRepositoryImpl(restaurantJpaRepository, restaurantDataAccessMapper);
    }

    @Test
    @DisplayName("Finds and maps Restaurant when JPA repository returns matching entities")
    void shouldReturnMappedRestaurantWhenEntitiesFound() {
        Restaurant queryRestaurant = buildQueryRestaurant();
        List<UUID> productIds = List.of(PRODUCT_UUID);
        List<RestaurantEntity> entities = List.of(RestaurantEntity.builder().restaurantId(RESTAURANT_UUID).build());
        Restaurant expectedRestaurant = mock(Restaurant.class);

        when(restaurantDataAccessMapper.restaurantToRestaurantProducts(queryRestaurant)).thenReturn(productIds);
        when(restaurantJpaRepository.findByRestaurantIdAndProductIdIn(RESTAURANT_UUID, productIds))
                .thenReturn(Optional.of(entities));
        when(restaurantDataAccessMapper.restaurantEntityToRestaurant(entities)).thenReturn(expectedRestaurant);

        Optional<Restaurant> result = restaurantRepository.findRestaurantInformation(queryRestaurant);

        assertTrue(result.isPresent());
        assertEquals(expectedRestaurant, result.get());
        verify(restaurantDataAccessMapper).restaurantEntityToRestaurant(entities);
    }

    @Test
    @DisplayName("Returns empty Optional when JPA repository returns Optional.empty()")
    void shouldReturnEmptyWhenRepositoryReturnsEmptyOptional() {
        Restaurant queryRestaurant = buildQueryRestaurant();
        List<UUID> productIds = List.of(PRODUCT_UUID);

        when(restaurantDataAccessMapper.restaurantToRestaurantProducts(queryRestaurant)).thenReturn(productIds);
        when(restaurantJpaRepository.findByRestaurantIdAndProductIdIn(RESTAURANT_UUID, productIds))
                .thenReturn(Optional.empty());

        Optional<Restaurant> result = restaurantRepository.findRestaurantInformation(queryRestaurant);

        assertTrue(result.isEmpty());
        verify(restaurantDataAccessMapper, never()).restaurantEntityToRestaurant(any());
    }

    @Test
    @DisplayName("Returns empty Optional when JPA repository returns an empty list inside Optional")
    void shouldReturnEmptyWhenRepositoryReturnsEmptyList() {
        Restaurant queryRestaurant = buildQueryRestaurant();
        List<UUID> productIds = List.of(PRODUCT_UUID);

        when(restaurantDataAccessMapper.restaurantToRestaurantProducts(queryRestaurant)).thenReturn(productIds);
        when(restaurantJpaRepository.findByRestaurantIdAndProductIdIn(RESTAURANT_UUID, productIds))
                .thenReturn(Optional.of(List.of()));

        Optional<Restaurant> result = restaurantRepository.findRestaurantInformation(queryRestaurant);

        assertTrue(result.isEmpty());
        verify(restaurantDataAccessMapper, never()).restaurantEntityToRestaurant(any());
    }

    private static Restaurant buildQueryRestaurant() {
        return Restaurant.builder()
                .restaurantId(new RestaurantId(RESTAURANT_UUID))
                .products(List.of(new Product(new ProductId(PRODUCT_UUID))))
                .build();
    }
}