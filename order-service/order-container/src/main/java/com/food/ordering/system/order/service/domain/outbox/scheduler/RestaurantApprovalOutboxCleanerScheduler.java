package com.food.ordering.system.order.service.domain.outbox.scheduler;

import com.food.ordering.system.domain.outbox.OutboxScheduler;
import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.order.service.domain.outbox.scheduler.approval.ApprovalOutboxHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@Slf4j
@Component
@EnableScheduling
public class RestaurantApprovalOutboxCleanerScheduler implements OutboxScheduler {

    private final ApprovalOutboxHelper approvalOutboxHelper;

    public RestaurantApprovalOutboxCleanerScheduler(ApprovalOutboxHelper approvalOutboxHelper) {
        this.approvalOutboxHelper = approvalOutboxHelper;
    }

    @Override
    @Scheduled(cron = "@midnight")
    public void processOutboxMessage() {

        final SagaStatus[] finalSagaStatus = {
                SagaStatus.SUCCEEDED,
                SagaStatus.FAILED,
                SagaStatus.COMPENSATED
        };
        approvalOutboxHelper.getApprovalOutboxMessageByOutboxStatusAndSagaStatus(OutboxStatus.COMPLETED,
                        finalSagaStatus)
                .ifPresent(outboxMessages -> {
                    log.info("Received {} OrderApprovalOutboxMessage foir clean-up. The payloads: {}",
                            outboxMessages.size(),
                            outboxMessages.stream()
                                    .map(outboxMessage -> outboxMessage.getPayload().toString())
                                    .collect(Collectors.joining("\n")));
                    approvalOutboxHelper.deleteApprovalOutboxMessageByOutboxStatusAndSagaStatus(
                            OutboxStatus.COMPLETED,
                            finalSagaStatus);
                    log.info("{} OrderApprovalOutboxMessage deleted!", outboxMessages.size());
                });
    }
}
