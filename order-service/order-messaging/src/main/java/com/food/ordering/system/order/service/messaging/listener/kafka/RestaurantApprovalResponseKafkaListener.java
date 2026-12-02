package com.food.ordering.system.order.service.messaging.listener.kafka;

import com.food.ordering.system.domain.event.payload.RestaurantOrderEventPayload;
import com.food.ordering.system.kafka.consumer.KafkaConsumer;
import com.food.ordering.system.kafka.order.avro.model.OrderApprovalStatus;
import com.food.ordering.system.kafka.producer.KafkaMessageHelper;
import com.food.ordering.system.messaging.DebeziumOp;
import com.food.ordering.system.order.service.domain.exception.OrderNotFoundException;
import com.food.ordering.system.order.service.domain.ports.input.message.listener.restaurantapproval.RestaurantApprovalResponseMessageListener;
import com.food.ordering.system.order.service.messaging.mapper.OrderMessagingDataMapper;
import debezium.restaurant.order_outbox.Envelope;
import debezium.restaurant.order_outbox.Value;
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
public class RestaurantApprovalResponseKafkaListener implements KafkaConsumer<Envelope> {
    private final RestaurantApprovalResponseMessageListener restaurantApprovalResponseMessageListener;
    private final OrderMessagingDataMapper orderMessagingDataMapper;
    private final KafkaMessageHelper kafkaMessageHelper;

    public RestaurantApprovalResponseKafkaListener(RestaurantApprovalResponseMessageListener restaurantApprovalResponseMessageListener,
                                                   OrderMessagingDataMapper orderMessagingDataMapper,
                                                   KafkaMessageHelper kafkaMessageHelper) {
        this.restaurantApprovalResponseMessageListener = restaurantApprovalResponseMessageListener;
        this.orderMessagingDataMapper = orderMessagingDataMapper;
        this.kafkaMessageHelper = kafkaMessageHelper;
    }

    @KafkaListener(id = "${kafka-consumer-config.restaurant-approval-consumer-group-id}",
            topics = "${order-service.restaurant-approval-response-topic-name}")
    @Override
    public void receive(@Payload List<Envelope> messages,
                        @Header(KafkaHeaders.RECEIVED_KEY) List<String> keys,
                        @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions,
                        @Header(KafkaHeaders.OFFSET) List<Long> offsets) {

        log.info("{} number of restaurant approval responses received ",
                messages.stream()
                        .filter(message -> message.getBefore() == null &&
                                DebeziumOp.CREATE.getValue().equals(message.getOp())).toList().size());

        messages.forEach(avroModel -> {
            if (avroModel.getBefore() == null && DebeziumOp.CREATE.getValue().equals(avroModel.getOp())) {
                log.info("Incoming message in RestaurantApprovalResponseKafkaListener: {}", avroModel);
                Value restaurantApprovalResponseAvroModel = avroModel.getAfter();
                RestaurantOrderEventPayload restaurantOrderEventPayload = kafkaMessageHelper
                        .getOrderEventPayload(restaurantApprovalResponseAvroModel.getPayload(),
                                RestaurantOrderEventPayload.class);
                try {
                    if (OrderApprovalStatus.APPROVED.name().equals(restaurantOrderEventPayload.getOrderApprovalStatus())) {
                        log.info("Processing approved for order id: {}", restaurantOrderEventPayload.getOrderId());
                        restaurantApprovalResponseMessageListener.orderApproved(orderMessagingDataMapper
                                .restaurantApprovalResponseAvroModelToRestaurantApprovalResponse(restaurantOrderEventPayload,
                                        restaurantApprovalResponseAvroModel));
                    } else if (OrderApprovalStatus.REJECTED.name().equals(restaurantOrderEventPayload.getOrderApprovalStatus())) {
                        log.info("Processing rejected for order id: {}, with failure messages: {}:",
                                restaurantOrderEventPayload.getOrderId(),
                                String.join(FAILURE_MESSAGE_DELIMITER, restaurantOrderEventPayload.getFailureMessages()));
                        restaurantApprovalResponseMessageListener.orderRejected(orderMessagingDataMapper
                                .restaurantApprovalResponseAvroModelToRestaurantApprovalResponse(restaurantOrderEventPayload,
                                        restaurantApprovalResponseAvroModel));
                    }
                } catch (OptimisticLockingFailureException optimisticLockingFailureException) {
                    //NO-OP for optimistic lock. This means another thread finished the work, do not throw error to prevent reading the data from kafka again (kafka on error retries reading again)
                    log.error("Optimistic locking exception in RestaurantApprovalResponseKafkaListener for order id: {}",
                            restaurantOrderEventPayload.getOrderId());
                } catch (OrderNotFoundException orderNotFoundException) {
                    //NO-OP for OrderNotFoundException.
                    log.error("No order found for order id: {}",
                            restaurantOrderEventPayload.getOrderId());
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
                                sqlException.getSQLState(), restaurantOrderEventPayload.getOrderId());
                }
            }
        });
    }
}
