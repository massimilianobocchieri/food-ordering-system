package com.food.ordering.system.payment.service.domain;

import com.food.ordering.system.payment.service.domain.config.PaymentServiceConfigData;
import com.food.ordering.system.payment.service.domain.dto.PaymentRequest;
import com.food.ordering.system.payment.service.domain.exception.PaymentApplicationServiceException;
import com.food.ordering.system.payment.service.domain.ports.input.message.listener.PaymentRequestMessageListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.function.Predicate;

@Slf4j
@Service
public class PaymentRequestMessageListenerImpl implements PaymentRequestMessageListener {

    private final PaymentRequestHelper paymentRequestHelper;
    private final PaymentServiceConfigData paymentServiceConfigData;

    public PaymentRequestMessageListenerImpl(PaymentRequestHelper paymentRequestHelper, PaymentServiceConfigData paymentServiceConfigData) {
        this.paymentRequestHelper = paymentRequestHelper;
        this.paymentServiceConfigData = paymentServiceConfigData;
    }

    @Override
    public void completePayment(PaymentRequest paymentRequest) {
        processPayment("completePayment", paymentRequest, paymentRequestHelper::persistPayment);
    }

    @Override
    public void cancelPayment(PaymentRequest paymentRequest) {
        processPayment("cancelPayment", paymentRequest, paymentRequestHelper::persistCancelPayment);
    }

    private void processPayment(String operationName,
                                PaymentRequest paymentRequest,
                                Predicate<PaymentRequest> operation) {
        int execution = 1;
        boolean result;
        do {
            try {
                result = operation.test(paymentRequest);
            } catch (OptimisticLockingFailureException e) {
                log.warn("Caught OptimisticLockingFailureException in {} with message {}!. " +
                        "Retrying for order id: {}!", operationName, e.getMessage(), paymentRequest.getOrderId());
                result = false;
            } finally {
                execution++;
            }
        } while (!result && execution <= paymentServiceConfigData.getMaxExecution());

        if (!result) {
            log.error("Could not complete {} operation for order id: {}. Throwing exception!",
                    operationName, paymentRequest.getOrderId());
            throw new PaymentApplicationServiceException(
                    "Could not complete " + operationName + " operation. Throwing exception!");
        }
    }
}
