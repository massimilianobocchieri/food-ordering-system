package com.food.ordering.system.order.service.domain.bdd;

import com.food.ordering.system.domain.outbox.OutboxStatus;
import com.food.ordering.system.domain.saga.SagaStatus;
import com.food.ordering.system.domain.valueobject.OrderApprovalStatus;
import com.food.ordering.system.domain.valueobject.OrderStatus;
import com.food.ordering.system.order.service.dataaccess.order.entity.OrderEntity;
import com.food.ordering.system.order.service.dataaccess.order.repository.OrderJpaRepository;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.entity.PaymentOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.payment.repository.PaymentOutboxJpaRepository;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.entity.ApprovalOutboxEntity;
import com.food.ordering.system.order.service.dataaccess.outbox.restaurantapproval.repository.ApprovalOutboxJpaRepository;
import com.food.ordering.system.order.service.domain.OrderApprovalSaga;
import com.food.ordering.system.order.service.domain.dto.message.RestaurantApprovalResponse;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.food.ordering.system.domain.saga.SagaConstants.ORDER_SAGA_NAME;
import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("unused")
public class OrderApprovalSagaStepsTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private OrderApprovalSaga orderApprovalSaga;

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @Autowired
    private ApprovalOutboxJpaRepository approvalOutboxJpaRepository;

    @Autowired
    private PaymentOutboxJpaRepository paymentOutboxJpaRepository;

    private static final UUID SAGA_ID = UUID.fromString("15a497c1-0f4b-4eff-b9f4-c402c8c07afa");
    private static final UUID ORDER_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb17");
    private static final UUID RESTAURANT_ID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb45");

    @Before
    public void setUpDatabase() throws SQLException {
        executeSqlScript("sql/OrderApprovalSagaTestSetUp.sql");
    }

    @After
    public void cleanUpDatabase() throws SQLException {
        executeSqlScript("sql/OrderApprovalSagaTestCleanUp.sql");
    }

    @Given("a paid order awaiting restaurant approval in the database")
    public void aPaidOrderAwaitingRestaurantApprovalInTheDatabase() {
        Optional<OrderEntity> order = orderJpaRepository.findById(ORDER_ID);
        assertTrue(order.isPresent());
        assertEquals(OrderStatus.PAID, order.get().getOrderStatus());
    }

    @When("the restaurant sends an {string} response for the order")
    public void theRestaurantSendsAnApprovedResponseForTheOrder(String status) {
        OrderApprovalStatus approvalStatus = OrderApprovalStatus.valueOf(status);
        orderApprovalSaga.process(buildApprovalResponse(approvalStatus, List.of()));
    }

    @When("the restaurant sends an {string} response twice for the same order")
    public void theRestaurantSendsAnApprovedResponseTwiceForTheSameOrder(String status) {
        OrderApprovalStatus approvalStatus = OrderApprovalStatus.valueOf(status);
        orderApprovalSaga.process(buildApprovalResponse(approvalStatus, List.of()));
        orderApprovalSaga.process(buildApprovalResponse(approvalStatus, List.of()));
    }

    @When("the restaurant sends a {string} response with reasons:")
    public void theRestaurantSendsARejectedResponseWithReasons(String status, DataTable reasonsTable) {
        OrderApprovalStatus approvalStatus = OrderApprovalStatus.valueOf(status);
        List<String> failureMessages = reasonsTable.asList();
        orderApprovalSaga.rollback(buildApprovalResponse(approvalStatus, failureMessages));
    }

    @Then("the order status becomes {string}")
    @Then("the order remains in status {string} without duplicate side effects")
    public void theOrderStatusBecomes(String expectedStatus) {
        Optional<OrderEntity> orderEntity = orderJpaRepository.findById(ORDER_ID);
        assertTrue(orderEntity.isPresent());
        assertEquals(OrderStatus.valueOf(expectedStatus), orderEntity.get().getOrderStatus());
    }

    @Then("both approval and payment outbox records are marked {string}")
    public void bothApprovalAndPaymentOutboxRecordsAreMarked(String expectedSagaStatus) {
        SagaStatus sagaStatus = SagaStatus.valueOf(expectedSagaStatus);

        Optional<ApprovalOutboxEntity> approvalOutbox = approvalOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(sagaStatus));
        assertTrue(approvalOutbox.isPresent());
        assertNotNull(approvalOutbox.get().getProcessedAt());

        Optional<PaymentOutboxEntity> paymentOutbox = paymentOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(sagaStatus));
        assertTrue(paymentOutbox.isPresent());
        assertNotNull(paymentOutbox.get().getProcessedAt());
    }

    @Then("the order status transitions to {string} with failure reason {string}")
    public void theOrderStatusTransitionsToWithFailureReason(String expectedStatus, String expectedReason) {
        Optional<OrderEntity> orderEntity = orderJpaRepository.findById(ORDER_ID);
        assertTrue(orderEntity.isPresent());
        assertEquals(OrderStatus.valueOf(expectedStatus), orderEntity.get().getOrderStatus());
        assertTrue(orderEntity.get().getFailureMessages().contains(expectedReason));
    }

    @Then("a compensating payment outbox message is created in status {string}")
    public void aCompensatingPaymentOutboxMessageIsCreatedInStatus(String expectedOutboxStatus) {
        Optional<PaymentOutboxEntity> compensatingPaymentOutbox = paymentOutboxJpaRepository
                .findByTypeAndSagaIdAndSagaStatusIn(ORDER_SAGA_NAME, SAGA_ID, List.of(SagaStatus.COMPENSATING));
        assertTrue(compensatingPaymentOutbox.isPresent());
        assertEquals(OrderStatus.CANCELLING, compensatingPaymentOutbox.get().getOrderStatus());
        assertEquals(OutboxStatus.valueOf(expectedOutboxStatus), compensatingPaymentOutbox.get().getOutboxStatus());
    }

    private RestaurantApprovalResponse buildApprovalResponse(OrderApprovalStatus status, List<String> failureMessages) {
        return RestaurantApprovalResponse.builder()
                .id(UUID.randomUUID().toString())
                .sagaId(SAGA_ID.toString())
                .orderId(ORDER_ID.toString())
                .restaurantId(RESTAURANT_ID.toString())
                .createdAt(Instant.now())
                .orderApprovalStatus(status)
                .failureMessages(failureMessages)
                .build();
    }

    private void executeSqlScript(String classpathLocation) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(classpathLocation));
        }
    }
}