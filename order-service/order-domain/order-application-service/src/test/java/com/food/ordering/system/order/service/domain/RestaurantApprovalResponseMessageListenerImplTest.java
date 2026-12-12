package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.order.service.domain.dto.message.RestaurantApprovalResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class RestaurantApprovalResponseMessageListenerImplTest {

    private static final String RESPONSE_ID = UUID.randomUUID().toString();
    private static final String SAGA_ID = UUID.randomUUID().toString();
    private static final String ORDER_ID = UUID.randomUUID().toString();
    private static final String RESTAURANT_ID = UUID.randomUUID().toString();

    @Mock
    private OrderApprovalSaga orderApprovalSaga;

    @InjectMocks
    private RestaurantApprovalResponseMessageListenerImpl restaurantApprovalResponseMessageListener;

    @Test
    @DisplayName("orderApproved: delegates processing to OrderApprovalSaga")
    void shouldDelegateToOrderApprovalSagaProcessWhenOrderApproved() {
        RestaurantApprovalResponse response = buildApprovalResponse(OrderApprovalStatus.APPROVED, List.of());

        restaurantApprovalResponseMessageListener.orderApproved(response);

        verify(orderApprovalSaga).process(response);
        verifyNoMoreInteractions(orderApprovalSaga);
    }

    @Test
    @DisplayName("orderRejected: delegates rollback to OrderApprovalSaga")
    void shouldDelegateToOrderApprovalSagaRollbackWhenOrderRejected() {
        RestaurantApprovalResponse response = buildApprovalResponse(
                OrderApprovalStatus.REJECTED,
                List.of("Product out of stock", "Kitchen closed")
        );

        restaurantApprovalResponseMessageListener.orderRejected(response);

        verify(orderApprovalSaga).rollback(response);
        verifyNoMoreInteractions(orderApprovalSaga);
    }

    @Test
    @DisplayName("orderRejected: handles null failureMessages gracefully without throwing NPE")
    void shouldHandleNullFailureMessagesGracefullyWhenOrderRejected() {
        RestaurantApprovalResponse response = buildApprovalResponse(OrderApprovalStatus.REJECTED, null);

        restaurantApprovalResponseMessageListener.orderRejected(response);

        verify(orderApprovalSaga).rollback(response);
        verifyNoMoreInteractions(orderApprovalSaga);
    }

    private static RestaurantApprovalResponse buildApprovalResponse(
            OrderApprovalStatus status,
            List<String> failureMessages
    ) {
        return RestaurantApprovalResponse.builder()
                .id(RESPONSE_ID)
                .sagaId(SAGA_ID)
                .orderId(ORDER_ID)
                .restaurantId(RESTAURANT_ID)
                .createdAt(Instant.now())
                .orderApprovalStatus(status)
                .failureMessages(failureMessages)
                .build();
    }
}