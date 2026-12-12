package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.order.service.domain.dto.message.PaymentResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class PaymentResponseMessageListenerImplTest {

    private static final String PAYMENT_ID = UUID.randomUUID().toString();
    private static final String SAGA_ID = UUID.randomUUID().toString();
    private static final String ORDER_ID = UUID.randomUUID().toString();
    private static final String CUSTOMER_ID = UUID.randomUUID().toString();
    private static final BigDecimal PRICE = new BigDecimal("200.00");

    @Mock
    private OrderPaymentSaga orderPaymentSaga;

    @InjectMocks
    private PaymentResponseMessageListenerImpl paymentResponseMessageListener;

    @Test
    @DisplayName("paymentCompleted: delegates processing to OrderPaymentSaga")
    void shouldDelegateToOrderPaymentSagaProcessWhenPaymentCompleted() {
        PaymentResponse response = buildPaymentResponse(PaymentStatus.COMPLETED, List.of());

        paymentResponseMessageListener.paymentCompleted(response);

        verify(orderPaymentSaga).process(response);
        verifyNoMoreInteractions(orderPaymentSaga);
    }

    @Test
    @DisplayName("paymentCancelled: delegates rollback to OrderPaymentSaga")
    void shouldDelegateToOrderPaymentSagaRollbackWhenPaymentCancelled() {
        PaymentResponse response = buildPaymentResponse(
                PaymentStatus.CANCELLED,
                List.of("Insufficient credit", "Payment rejected")
        );

        paymentResponseMessageListener.paymentCancelled(response);

        verify(orderPaymentSaga).rollback(response);
        verifyNoMoreInteractions(orderPaymentSaga);
    }

    private static PaymentResponse buildPaymentResponse(PaymentStatus status, List<String> failureMessages) {
        return PaymentResponse.builder()
                .id(PAYMENT_ID)
                .sagaId(SAGA_ID)
                .orderId(ORDER_ID)
                .paymentId(PAYMENT_ID)
                .customerId(CUSTOMER_ID)
                .price(PRICE)
                .createdAt(Instant.now())
                .paymentStatus(status)
                .failureMessages(failureMessages)
                .build();
    }
}