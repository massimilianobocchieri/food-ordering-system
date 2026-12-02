package com.food.ordering.system.order.service.messaging.listener.kafka;

import com.food.ordering.system.kafka.consumer.KafkaConsumer;
import com.food.ordering.system.kafka.order.avro.model.PaymentStatus;
import com.food.ordering.system.kafka.producer.KafkaMessageHelper;
import com.food.ordering.system.messaging.DebeziumOp;
import com.food.ordering.system.order.service.domain.exception.OrderDomainException;
import com.food.ordering.system.order.service.domain.exception.OrderNotFoundException;
import com.food.ordering.system.order.service.domain.outbox.model.payment.PaymentOrderEventPayload;
import com.food.ordering.system.order.service.domain.ports.input.message.listener.payment.PaymentResponseMessageListener;
import com.food.ordering.system.order.service.messaging.mapper.OrderMessagingDataMapper;
import debezium.payment.order_outbox.Envelope;
import debezium.payment.order_outbox.Value;
import lombok.extern.slf4j.Slf4j;
import org.postgresql.util.PSQLState;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.sql.SQLException;
import java.util.List;

import static com.food.ordering.system.order.service.domain.entity.Order.FAILURE_MESSAGE_DELIMITER;

@Slf4j
@Component
public class PaymentResponseKafkaListener implements KafkaConsumer<Envelope> {

    private final PaymentResponseMessageListener paymentResponseMessageListener;
    private final OrderMessagingDataMapper orderMessagingDataMapper;
    private final KafkaMessageHelper kafkaMessageHelper;

    public PaymentResponseKafkaListener(PaymentResponseMessageListener paymentResponseMessageListener,
                                        OrderMessagingDataMapper orderMessagingDataMapper,
                                        KafkaMessageHelper kafkaMessageHelper) {
        this.paymentResponseMessageListener = paymentResponseMessageListener;
        this.orderMessagingDataMapper = orderMessagingDataMapper;
        this.kafkaMessageHelper = kafkaMessageHelper;
    }

    @Override
    @KafkaListener(id = "${kafka-consumer-config.payment-consumer-group-id}", topics = "${order-service.payment-response-topic-name}")
    public void receive(@Payload List<Envelope> messages,
                        @Header(KafkaHeaders.RECEIVED_KEY) List<String> keys,
                        @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions,
                        @Header(KafkaHeaders.OFFSET) List<Long> offsets) {
        log.info("{} number of payment responses received!",
                messages.stream().filter(message -> message.getBefore() == null
                                && message.getOp().equals(DebeziumOp.CREATE.getValue()))
                        .toList().size());

        messages.forEach(avroModel -> {
            if (avroModel.getBefore() == null && avroModel.getOp().equals(DebeziumOp.CREATE.getValue())) {
                log.info("Incoming message in PaymentResponseKafkaListener: {}", avroModel);
                Value paymentResponseAvroModel = avroModel.getAfter();
                PaymentOrderEventPayload paymentOrderEventPayload = kafkaMessageHelper
                        .getOrderEventPayload(paymentResponseAvroModel.getPayload(),
                                PaymentOrderEventPayload.class);
                try {
                    if (PaymentStatus.COMPLETED.name().equals(paymentResponseAvroModel.getPaymentStatus())) {
                        log.info("Processing successful payment for order id: {}", paymentOrderEventPayload.getOrderId());
                        paymentResponseMessageListener.paymentCompleted(orderMessagingDataMapper.paymentResponseAvroModelToPaymentResponse(paymentOrderEventPayload,
                                paymentResponseAvroModel));
                    } else if (PaymentStatus.CANCELLED.name().equals(paymentResponseAvroModel.getPaymentStatus()) ||
                            PaymentStatus.FAILED.name().equals(paymentResponseAvroModel.getPaymentStatus())) {
                        log.info("Processing unsuccessful payment for order id: {}, with failure messages: {}",
                                paymentOrderEventPayload.getOrderId(),
                                String.join(FAILURE_MESSAGE_DELIMITER, paymentOrderEventPayload.getFailureMessages()));
                        paymentResponseMessageListener.paymentCancelled(orderMessagingDataMapper.paymentResponseAvroModelToPaymentResponse(paymentOrderEventPayload,
                                paymentResponseAvroModel));
                    }
                } catch (OptimisticLockingFailureException optimisticLockingFailureException) {
                    //NO-OP for optimistic lock. This means another thread finished the work on the order aggregate
                    // do not throw error to prevent reading the data from kafka again (kafka on error retries reading again)
                    log.error("Optimistic locking exception in PaymentResponseKafkaListener for order id: {}",
                            paymentOrderEventPayload.getOrderId());
                } catch (OrderNotFoundException orderNotFoundException) {
                    //NO-OP for OrderNotFoundException.
                    log.error("No order found for order id: {}",
                            paymentOrderEventPayload.getOrderId());
                } catch (DataAccessException dataAccessException) {
                    SQLException sqlException = (SQLException) dataAccessException.getRootCause();
                    if (sqlException != null &&
                            sqlException.getSQLState() != null &&
                            sqlException.getSQLState().equals(PSQLState.UNIQUE_VIOLATION.getState()))
                        //NO-OP unique constraint exception - this is related to the outbox table/item
                        //coz in distributed system that message might be published twice by payment scheduler or debezium
                        //coz of network failure, component crash with no commit
                        log.error("Caught unique constraint exception with sql state: {}" +
                                        "in PaymentResponseKafkaListener for order id: {}",
                                sqlException.getSQLState(), paymentOrderEventPayload.getOrderId());
                }
            }

        });
    }
}
