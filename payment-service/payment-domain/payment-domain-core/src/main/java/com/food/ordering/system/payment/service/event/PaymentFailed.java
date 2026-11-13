package com.food.ordering.system.payment.service.event;

import com.food.ordering.system.payment.service.entity.Payment;

import java.time.ZonedDateTime;
import java.util.List;

public class PaymentFailed extends PaymentEvent{
    public PaymentFailed(Payment payment, ZonedDateTime createdAt, List<String> failureMessages) {
        super(payment, createdAt, failureMessages);
    }
}
