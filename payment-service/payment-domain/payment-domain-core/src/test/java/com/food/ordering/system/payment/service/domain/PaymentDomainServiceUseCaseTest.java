package com.food.ordering.system.payment.service.domain;

import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.OrderId;
import com.food.ordering.system.domain.valueobject.PaymentStatus;
import com.food.ordering.system.payment.service.domain.entity.CreditEntry;
import com.food.ordering.system.payment.service.domain.entity.CreditHistory;
import com.food.ordering.system.payment.service.domain.entity.Payment;
import com.food.ordering.system.payment.service.domain.event.PaymentCancelledEvent;
import com.food.ordering.system.payment.service.domain.event.PaymentCompletedEvent;
import com.food.ordering.system.payment.service.domain.event.PaymentEvent;
import com.food.ordering.system.payment.service.domain.event.PaymentFailedEvent;
import com.food.ordering.system.payment.service.domain.valueobject.CreditEntryId;
import com.food.ordering.system.payment.service.domain.valueobject.CreditHistoryId;
import com.food.ordering.system.payment.service.domain.valueobject.PaymentId;
import com.food.ordering.system.payment.service.domain.valueobject.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaymentDomainServiceUseCaseTest {

    private PaymentDomainServiceUseCase paymentDomainService;

    private static final CustomerId CUSTOMER_ID = new CustomerId(UUID.randomUUID());
    private static final OrderId ORDER_ID = new OrderId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        paymentDomainService = new PaymentDomainServiceUseCase();
    }

    @Test
    void validateAndInitiatePaymentSucceedsWhenCreditAndHistoryAreConsistent() {
        Payment payment = buildPayment(new BigDecimal("100.00"));
        CreditEntry creditEntry = buildCreditEntry(new BigDecimal("500.00"));
        List<CreditHistory> histories = buildCreditHistoryList(new BigDecimal("500.00"));
        List<String> failureMessages = new ArrayList<>();

        PaymentEvent event = paymentDomainService.validateAndInitiatePayment(
                payment, creditEntry, histories, failureMessages);

        assertInstanceOf(PaymentCompletedEvent.class, event);
        assertTrue(failureMessages.isEmpty());
        assertEquals(PaymentStatus.COMPLETED, payment.getPaymentStatus());
        assertNotNull(payment.getId());
        assertNotNull(payment.getCreatedAt());
        assertEquals(new Money(new BigDecimal("400.00")), creditEntry.getTotalCreditAmount());
        assertEquals(2, histories.size());
        assertEquals(TransactionType.DEBIT, histories.get(1).getTransactionType());
        assertEquals(new Money(new BigDecimal("100.00")), histories.get(1).getAmount());
    }

    @Test
    void validateAndInitiatePaymentFailsWhenCustomerCreditIsInsufficient() {
        Payment payment = buildPayment(new BigDecimal("600.00"));
        CreditEntry creditEntry = buildCreditEntry(new BigDecimal("500.00"));
        List<CreditHistory> histories = buildCreditHistoryList(new BigDecimal("500.00"));
        List<String> failureMessages = new ArrayList<>();

        PaymentEvent event = paymentDomainService.validateAndInitiatePayment(
                payment, creditEntry, histories, failureMessages);

        assertInstanceOf(PaymentFailedEvent.class, event);
        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertFalse(failureMessages.isEmpty());
        assertTrue(failureMessages.getFirst().contains("doesn't have enough credit for payment"));
    }

    @Test
    void validateAndInitiatePaymentFailsWhenCreditHistoryDoesNotMatchCreditEntry() {
        Payment payment = buildPayment(new BigDecimal("100.00"));
        CreditEntry creditEntry = buildCreditEntry(new BigDecimal("500.00"));
        List<CreditHistory> histories = buildCreditHistoryList(new BigDecimal("300.00"));
        List<String> failureMessages = new ArrayList<>();

        PaymentEvent event = paymentDomainService.validateAndInitiatePayment(
                payment, creditEntry, histories, failureMessages);

        assertInstanceOf(PaymentFailedEvent.class, event);
        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertTrue(failureMessages.stream()
                .anyMatch(msg -> msg.contains("Credit history total is not equal to current credit")));
    }

    @Test
    void validateAndInitiatePaymentFailsWhenPaymentPriceIsZeroOrNegative() {
        Payment payment = buildPayment(BigDecimal.ZERO);
        CreditEntry creditEntry = buildCreditEntry(new BigDecimal("500.00"));
        List<CreditHistory> histories = buildCreditHistoryList(new BigDecimal("500.00"));
        List<String> failureMessages = new ArrayList<>();

        PaymentEvent event = paymentDomainService.validateAndInitiatePayment(
                payment, creditEntry, histories, failureMessages);

        assertInstanceOf(PaymentFailedEvent.class, event);
        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertTrue(failureMessages.contains("Total price must be greater than zero!"));
    }

    @Test
    void validateAndCancelPaymentSucceedsAndRefundsCreditEntry() {
        Payment payment = Payment.builder()
                .paymentId(new PaymentId(UUID.randomUUID()))
                .orderId(ORDER_ID)
                .customerId(CUSTOMER_ID)
                .price(new Money(new BigDecimal("100.00")))
                .build();
        CreditEntry creditEntry = buildCreditEntry(new BigDecimal("400.00"));
        List<CreditHistory> histories = buildCreditHistoryList(new BigDecimal("500.00"));
        List<String> failureMessages = new ArrayList<>();

        PaymentEvent event = paymentDomainService.validateAndCancelPayment(
                payment, creditEntry, histories, failureMessages);

        assertInstanceOf(PaymentCancelledEvent.class, event);
        assertTrue(failureMessages.isEmpty());
        assertEquals(PaymentStatus.CANCELLED, payment.getPaymentStatus());
        assertEquals(new Money(new BigDecimal("500.00")), creditEntry.getTotalCreditAmount());
        assertEquals(2, histories.size());
        assertEquals(TransactionType.CREDIT, histories.get(1).getTransactionType());
    }

    @Test
    void validateAndCancelPaymentFailsWhenPaymentPriceIsInvalid() {
        Payment payment = Payment.builder()
                .paymentId(new PaymentId(UUID.randomUUID()))
                .orderId(ORDER_ID)
                .customerId(CUSTOMER_ID)
                .price(Money.ZERO)
                .build();
        CreditEntry creditEntry = buildCreditEntry(new BigDecimal("400.00"));
        List<CreditHistory> histories = buildCreditHistoryList(new BigDecimal("500.00"));
        List<String> failureMessages = new ArrayList<>();

        PaymentEvent event = paymentDomainService.validateAndCancelPayment(
                payment, creditEntry, histories, failureMessages);

        assertInstanceOf(PaymentFailedEvent.class, event);
        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertTrue(failureMessages.contains("Total price must be greater than zero!"));
    }

    private static Payment buildPayment(BigDecimal amount) {
        return Payment.builder()
                .orderId(ORDER_ID)
                .customerId(CUSTOMER_ID)
                .price(new Money(amount))
                .build();
    }

    private static CreditEntry buildCreditEntry(BigDecimal totalCredit) {
        return CreditEntry.builder()
                .creditEntryId(new CreditEntryId(UUID.randomUUID()))
                .customerId(CUSTOMER_ID)
                .totalCreditAmount(new Money(totalCredit))
                .build();
    }

    private static List<CreditHistory> buildCreditHistoryList(BigDecimal initialCredit) {
        List<CreditHistory> list = new ArrayList<>();
        list.add(CreditHistory.builder()
                .creditHistoryId(new CreditHistoryId(UUID.randomUUID()))
                .customerId(CUSTOMER_ID)
                .amount(new Money(initialCredit))
                .transactionType(TransactionType.CREDIT)
                .build());
        return list;
    }
}