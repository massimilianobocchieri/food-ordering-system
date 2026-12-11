package com.food.ordering.system.order.service.domain.outbox.scheduler;

import com.food.ordering.system.domain.outbox.OutboxScheduler;
import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.order.service.domain.outbox.scheduler.payment.PaymentOutboxHelper;
import com.food.ordering.system.domain.saga.SagaStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@Slf4j
@Component
@EnableScheduling
public class PaymentOutboxCleanerScheduler implements OutboxScheduler {

    private final PaymentOutboxHelper paymentOutboxHelper;

    public PaymentOutboxCleanerScheduler(PaymentOutboxHelper paymentOutboxHelper) {
        this.paymentOutboxHelper = paymentOutboxHelper;
    }

    @Override
    @Scheduled(cron = "@midnight")
    public void processOutboxMessage() {
        SagaStatus[] finalSagaStatus = {
                SagaStatus.SUCCEEDED,
                SagaStatus.FAILED,
                SagaStatus.COMPENSATED
        };
        paymentOutboxHelper.
                getPaymentOutboxMessageByOutboxStatusAndSagaStatus(OutboxStatus.COMPLETED,
                        finalSagaStatus)
                .ifPresent(outboxMessages -> {
                    log.info("Received {} OrderPaymentOutboxMessage for clean-up. The payload: {}", outboxMessages.size(),
                            outboxMessages.stream()
                                    .map(outboxMessage -> outboxMessage.getPayload().toString())
                                    .collect(Collectors.joining("\n")));
                    //TODO Possible optimization: add the processed messages to an archive table to be analyzed in the future before deleting
                    paymentOutboxHelper.deletePaymentOutboxMessageByOutboxStatusAndSagaStatus(OutboxStatus.COMPLETED,
                            finalSagaStatus);
                    log.info("{} OrderPaymentOutboxMessage deleted!", outboxMessages.size());
                });
    }
}
