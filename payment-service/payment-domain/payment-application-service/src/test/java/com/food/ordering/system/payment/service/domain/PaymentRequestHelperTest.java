package com.food.ordering.system.payment.service.domain;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.payment.service.domain.dto.PaymentRequest;
import com.food.ordering.system.payment.service.domain.entity.CreditEntry;
import com.food.ordering.system.payment.service.domain.entity.CreditHistory;
import com.food.ordering.system.payment.service.domain.entity.Payment;
import com.food.ordering.system.payment.service.domain.event.PaymentCancelledEvent;
import com.food.ordering.system.payment.service.domain.event.PaymentCompletedEvent;
import com.food.ordering.system.payment.service.domain.event.PaymentFailedEvent;
import com.food.ordering.system.payment.service.domain.exception.PaymentApplicationServiceException;
import com.food.ordering.system.payment.service.domain.exception.PaymentNotFoundException;
import com.food.ordering.system.payment.service.domain.mapper.PaymentDataMapper;
import com.food.ordering.system.payment.service.domain.outbox.model.OrderEventPayload;
import com.food.ordering.system.payment.service.domain.outbox.model.OrderOutboxMessage;
import com.food.ordering.system.payment.service.domain.outbox.scheduler.OrderOutboxHelper;
import com.food.ordering.system.payment.service.domain.ports.output.repository.CreditEntryRepository;
import com.food.ordering.system.payment.service.domain.ports.output.repository.CreditHistoryRepository;
import com.food.ordering.system.payment.service.domain.ports.output.repository.PaymentRepository;
import com.food.ordering.system.payment.service.domain.valueobject.CreditEntryId;
import com.food.ordering.system.payment.service.domain.valueobject.CreditHistoryId;
import com.food.ordering.system.payment.service.domain.valueobject.PaymentId;
import com.food.ordering.system.payment.service.domain.valueobject.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRequestHelperTest {

    @Mock
    private PaymentDomainService paymentDomainService;
    @Mock
    private PaymentDataMapper paymentDataMapper;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private CreditEntryRepository creditEntryRepository;
    @Mock
    private CreditHistoryRepository creditHistoryRepository;
    @Mock
    private OrderOutboxHelper orderOutboxHelper;

    private PaymentRequestHelper paymentRequestHelper;

    private static final UUID SAGA_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final BigDecimal PRICE = new BigDecimal("100.00");

    @BeforeEach
    void setUp() {
        paymentRequestHelper = new PaymentRequestHelper(
                paymentDomainService,
                paymentDataMapper,
                paymentRepository,
                creditEntryRepository,
                creditHistoryRepository,
                orderOutboxHelper
        );
    }

    @Test
    void persistPaymentReturnsTrueImmediatelyWhenOutboxMessageAlreadyCompleted() {
        PaymentRequest request = buildPaymentRequest();
        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.COMPLETED))
                .thenReturn(Optional.of(OrderOutboxMessage.builder().build()));

        boolean result = paymentRequestHelper.persistPayment(request);

        assertTrue(result);
        verifyNoInteractions(paymentRepository, creditEntryRepository, creditHistoryRepository, paymentDomainService);
    }

    @Test
    void persistPaymentSucceedsAndPersistsAllEntitiesAndOutbox() {
        PaymentRequest request = buildPaymentRequest();
        Payment payment = buildPayment(PaymentStatus.COMPLETED);
        CreditEntry creditEntry = buildCreditEntry(1);
        List<CreditHistory> histories = buildHistories();
        OrderEventPayload payload = OrderEventPayload.builder().build();

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.COMPLETED))
                .thenReturn(Optional.empty());
        when(paymentDataMapper.paymentRequestModelToPayment(request)).thenReturn(payment);
        when(creditEntryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(creditEntry));
        when(creditHistoryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(histories));
        when(paymentDomainService.validateAndInitiatePayment(eq(payment), eq(creditEntry), eq(histories), any()))
                .thenReturn(new PaymentCompletedEvent(payment, ZonedDateTime.now()));
        when(paymentDataMapper.paymentEventToOrderEventPayload(any())).thenReturn(payload);

        boolean result = paymentRequestHelper.persistPayment(request);

        assertTrue(result);
        verify(paymentRepository).save(payment);
        verify(creditEntryRepository).save(creditEntry);
        verify(creditHistoryRepository).save(histories.getLast());
        verify(orderOutboxHelper).saveOrderOutboxMessage(payload, PaymentStatus.COMPLETED, OutboxStatus.STARTED, SAGA_ID);
    }

    @Test
    void persistPaymentWithBusinessFailureAndSameVersionPersistsFailedPaymentAndOutboxOnly() {
        PaymentRequest request = buildPaymentRequest();
        Payment payment = buildPayment(PaymentStatus.FAILED);
        CreditEntry creditEntry = buildCreditEntry(1);
        List<CreditHistory> histories = buildHistories();
        OrderEventPayload payload = OrderEventPayload.builder().build();

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.COMPLETED))
                .thenReturn(Optional.empty());
        when(paymentDataMapper.paymentRequestModelToPayment(request)).thenReturn(payment);
        when(creditEntryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(creditEntry));
        when(creditHistoryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(histories));
        when(paymentDomainService.validateAndInitiatePayment(eq(payment), eq(creditEntry), eq(histories), any()))
                .thenAnswer(invocation -> {
                    List<String> failureMessages = invocation.getArgument(3);
                    failureMessages.add("Insufficient credit");
                    return new PaymentFailedEvent(payment, ZonedDateTime.now(), failureMessages);
                });
        when(paymentDataMapper.paymentEventToOrderEventPayload(any())).thenReturn(payload);

        boolean result = paymentRequestHelper.persistPayment(request);

        assertTrue(result);
        verify(creditEntryRepository).detach(new CustomerId(CUSTOMER_ID));
        verify(paymentRepository).save(payment);
        verify(creditEntryRepository, never()).save(any());
        verify(creditHistoryRepository, never()).save(any());
        verify(orderOutboxHelper).saveOrderOutboxMessage(payload, PaymentStatus.FAILED, OutboxStatus.STARTED, SAGA_ID);
    }

    @Test
    void persistPaymentWithBusinessFailureAndConcurrentVersionChangeReturnsFalseWithoutSaving() {
        PaymentRequest request = buildPaymentRequest();
        Payment payment = buildPayment(PaymentStatus.FAILED);
        CreditEntry staleCreditEntry = buildCreditEntry(1);
        CreditEntry refreshedCreditEntry = buildCreditEntry(2);
        List<CreditHistory> histories = buildHistories();

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.COMPLETED))
                .thenReturn(Optional.empty());
        when(paymentDataMapper.paymentRequestModelToPayment(request)).thenReturn(payment);
        when(creditEntryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID)))
                .thenReturn(Optional.of(staleCreditEntry))
                .thenReturn(Optional.of(refreshedCreditEntry));
        when(creditHistoryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(histories));
        when(paymentDomainService.validateAndInitiatePayment(eq(payment), eq(staleCreditEntry), eq(histories), any()))
                .thenAnswer(invocation -> {
                    List<String> failureMessages = invocation.getArgument(3);
                    failureMessages.add("Insufficient credit");
                    return new PaymentFailedEvent(payment, ZonedDateTime.now(), failureMessages);
                });

        boolean result = paymentRequestHelper.persistPayment(request);

        assertFalse(result);
        verify(paymentRepository, never()).save(any());
        verify(creditEntryRepository, never()).save(any());
        verify(orderOutboxHelper, never()).saveOrderOutboxMessage(any(), any(), any(), any());
    }

    @Test
    void persistPaymentThrowsWhenCreditEntryNotFound() {
        PaymentRequest request = buildPaymentRequest();
        Payment payment = buildPayment(null);

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.COMPLETED))
                .thenReturn(Optional.empty());
        when(paymentDataMapper.paymentRequestModelToPayment(request)).thenReturn(payment);
        when(creditEntryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.empty());

        assertThrows(PaymentApplicationServiceException.class, () -> paymentRequestHelper.persistPayment(request));
    }

    @Test
    void persistCancelPaymentReturnsTrueImmediatelyWhenOutboxMessageAlreadyCancelled() {
        PaymentRequest request = buildPaymentRequest();
        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.CANCELLED))
                .thenReturn(Optional.of(OrderOutboxMessage.builder().build()));

        boolean result = paymentRequestHelper.persistCancelPayment(request);

        assertTrue(result);
        verifyNoInteractions(paymentRepository, creditEntryRepository, creditHistoryRepository, paymentDomainService);
    }

    @Test
    void persistCancelPaymentThrowsWhenPaymentNotFound() {
        PaymentRequest request = buildPaymentRequest();
        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.CANCELLED))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());

        assertThrows(PaymentNotFoundException.class, () -> paymentRequestHelper.persistCancelPayment(request));
    }

    @Test
    void persistCancelPaymentSucceedsAndPersistsRefundAndOutbox() {
        PaymentRequest request = buildPaymentRequest();
        Payment payment = buildPayment(PaymentStatus.CANCELLED);
        CreditEntry creditEntry = buildCreditEntry(1);
        List<CreditHistory> histories = buildHistories();
        OrderEventPayload payload = OrderEventPayload.builder().build();

        when(orderOutboxHelper.getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(SAGA_ID, PaymentStatus.CANCELLED))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));
        when(creditEntryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(creditEntry));
        when(creditHistoryRepository.findByCustomerId(new CustomerId(CUSTOMER_ID))).thenReturn(Optional.of(histories));
        when(paymentDomainService.validateAndCancelPayment(eq(payment), eq(creditEntry), eq(histories), any()))
                .thenReturn(new PaymentCancelledEvent(payment, ZonedDateTime.now()));
        when(paymentDataMapper.paymentEventToOrderEventPayload(any())).thenReturn(payload);

        boolean result = paymentRequestHelper.persistCancelPayment(request);

        assertTrue(result);
        verify(paymentRepository).save(payment);
        verify(creditEntryRepository).save(creditEntry);
        verify(creditHistoryRepository).save(histories.getLast());
        verify(orderOutboxHelper).saveOrderOutboxMessage(payload, PaymentStatus.CANCELLED, OutboxStatus.STARTED, SAGA_ID);
    }

    private static PaymentRequest buildPaymentRequest() {
        return PaymentRequest.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(SAGA_ID.toString())
                .orderId(ORDER_ID.toString())
                .customerId(CUSTOMER_ID.toString())
                .price(PRICE)
                .build();
    }

    private static Payment buildPayment(PaymentStatus status) {
        return Payment.builder()
                .paymentId(new PaymentId(UUID.randomUUID()))
                .orderId(new OrderId(ORDER_ID))
                .customerId(new CustomerId(CUSTOMER_ID))
                .price(new Money(PRICE))
                .paymentStatus(status)
                .build();
    }

    private static CreditEntry buildCreditEntry(int version) {
        return CreditEntry.builder()
                .creditEntryId(new CreditEntryId(UUID.randomUUID()))
                .customerId(new CustomerId(CUSTOMER_ID))
                .totalCreditAmount(new Money(new BigDecimal("500.00")))
                .version(version)
                .build();
    }

    private static List<CreditHistory> buildHistories() {
        List<CreditHistory> list = new ArrayList<>();
        list.add(CreditHistory.builder()
                .creditHistoryId(new CreditHistoryId(UUID.randomUUID()))
                .customerId(new CustomerId(CUSTOMER_ID))
                .amount(new Money(new BigDecimal("500.00")))
                .transactionType(TransactionType.CREDIT)
                .build());
        return list;
    }
}