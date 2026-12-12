package com.food.ordering.system.restaurant.service.domain;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.valueobject.*;
import com.food.ordering.system.restaurant.service.domain.dto.RestaurantApprovalRequest;
import com.food.ordering.system.restaurant.service.domain.entity.OrderApproval;
import com.food.ordering.system.restaurant.service.domain.entity.OrderDetail;
import com.food.ordering.system.restaurant.service.domain.entity.Product;
import com.food.ordering.system.restaurant.service.domain.entity.Restaurant;
import com.food.ordering.system.restaurant.service.domain.event.OrderApprovedEvent;
import com.food.ordering.system.restaurant.service.domain.exception.RestaurantNotFoundException;
import com.food.ordering.system.restaurant.service.domain.mapper.RestaurantDataMapper;
import com.food.ordering.system.restaurant.service.domain.outbox.model.OrderOutboxMessage;
import com.food.ordering.system.restaurant.service.domain.outbox.model.RestaurantOrderEventPayload;
import com.food.ordering.system.restaurant.service.domain.outbox.scheduler.OrderOutboxHelper;
import com.food.ordering.system.restaurant.service.domain.ports.output.repository.OrderApprovalRepository;
import com.food.ordering.system.restaurant.service.domain.ports.output.repository.RestaurantRepository;
import com.food.ordering.system.restaurant.service.domain.valueobject.OrderApprovalId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RestaurantApprovalRequestHelperTest {

    @Mock
    private RestaurantDomainService restaurantDomainService;
    @Mock
    private RestaurantDataMapper restaurantDataMapper;
    @Mock
    private RestaurantRepository restaurantRepository;
    @Mock
    private OrderApprovalRepository orderApprovalRepository;
    @Mock
    private OrderOutboxHelper orderOutboxHelper;

    private RestaurantApprovalRequestHelper helper;

    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID RESTAURANT_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        helper = new RestaurantApprovalRequestHelper(
                restaurantDomainService,
                restaurantDataMapper,
                restaurantRepository,
                orderApprovalRepository,
                orderOutboxHelper
        );
    }

    @Test
    void persistOrderApprovalSkipsProcessingWhenOutboxMessageAlreadyCompleted() {
        RestaurantApprovalRequest request = buildRequest();
        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndOutboxStatus(SAGA_ID, OutboxStatus.COMPLETED))
                .thenReturn(Optional.of(OrderOutboxMessage.builder().build()));

        helper.persistOrderApproval(request);

        verifyNoInteractions(restaurantRepository, orderApprovalRepository, restaurantDomainService);
    }

    @Test
    void persistOrderApprovalThrowsWhenRestaurantNotFound() {
        RestaurantApprovalRequest request = buildRequest();
        Restaurant mappedRestaurant = buildRestaurantFromRequest();

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndOutboxStatus(SAGA_ID, OutboxStatus.COMPLETED))
                .thenReturn(Optional.empty());
        when(restaurantDataMapper.restaurantApprovalRequestToRestaurant(request)).thenReturn(mappedRestaurant);
        when(restaurantRepository.findRestaurantInformation(mappedRestaurant)).thenReturn(Optional.empty());

        assertThrows(RestaurantNotFoundException.class, () -> helper.persistOrderApproval(request));
        verifyNoInteractions(orderApprovalRepository);
    }

    @Test
    void persistOrderApprovalUpdatesProductDetailsAndSavesApprovalAndOutbox() {
        RestaurantApprovalRequest request = buildRequest();
        Restaurant mappedRestaurant = buildRestaurantFromRequest();
        Restaurant dbRestaurant = buildRestaurantFromDb();
        OrderApproval approval = OrderApproval.builder()
                .orderApprovalId(new OrderApprovalId(UUID.randomUUID()))
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .orderId(new OrderId(ORDER_ID))
                .orderApprovalStatus(OrderApprovalStatus.APPROVED)
                .build();
        OrderApprovedEvent event = new OrderApprovedEvent(
                approval, new RestaurantId(RESTAURANT_ID), List.of(), ZonedDateTime.now());
        RestaurantOrderEventPayload payload = RestaurantOrderEventPayload.builder().build();

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndOutboxStatus(SAGA_ID, OutboxStatus.COMPLETED))
                .thenReturn(Optional.empty());
        when(restaurantDataMapper.restaurantApprovalRequestToRestaurant(request)).thenReturn(mappedRestaurant);
        when(restaurantRepository.findRestaurantInformation(mappedRestaurant)).thenReturn(Optional.of(dbRestaurant));
        when(restaurantDomainService.validateOrder(eq(mappedRestaurant), any())).thenAnswer(invocation -> {
            mappedRestaurant.constructOrderApproval(OrderApprovalStatus.APPROVED);
            return event;
        });
        when(restaurantDataMapper.orderApprovalEventToOrderEventPayload(event)).thenReturn(payload);

        helper.persistOrderApproval(request);

        Product enrichedProduct = mappedRestaurant.getOrderDetail().getProducts().getFirst();
        assertEquals("Pizza Margherita", enrichedProduct.getName());
        assertEquals(new Money(new BigDecimal("25.00")), enrichedProduct.getPrice());
        assertTrue(enrichedProduct.isAvailable());
        verify(orderApprovalRepository).save(mappedRestaurant.getOrderApproval());
        verify(orderOutboxHelper).saveOrderOutboxMessage(
                payload, OrderApprovalStatus.APPROVED, OutboxStatus.STARTED, SAGA_ID);
    }

    private static RestaurantApprovalRequest buildRequest() {
        return RestaurantApprovalRequest.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(SAGA_ID.toString())
                .orderId(ORDER_ID.toString())
                .restaurantId(RESTAURANT_ID.toString())
                .restaurantOrderStatus(RestaurantOrderStatus.PAID)
                .price(new BigDecimal("50.00"))
                .build();
    }

    private static Restaurant buildRestaurantFromRequest() {
        return Restaurant.builder()
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .orderDetail(OrderDetail.builder()
                        .orderStatus(OrderStatus.PAID)
                        .totalAmount(new Money(new BigDecimal("50.00")))
                        .products(List.of(Product.builder()
                                .productId(new ProductId(PRODUCT_ID))
                                .quantity(2)
                                .build()))
                        .build())
                .build();
    }

    private static Restaurant buildRestaurantFromDb() {
        return Restaurant.builder()
                .restaurantId(new RestaurantId(RESTAURANT_ID))
                .active(true)
                .orderDetail(OrderDetail.builder()
                        .products(List.of(Product.builder()
                                .productId(new ProductId(PRODUCT_ID))
                                .name("Pizza Margherita")
                                .price(new Money(new BigDecimal("25.00")))
                                .available(true)
                                .build()))
                        .build())
                .build();
    }
}