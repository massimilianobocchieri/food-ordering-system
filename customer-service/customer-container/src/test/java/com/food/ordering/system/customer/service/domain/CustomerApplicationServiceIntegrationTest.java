package com.food.ordering.system.customer.service.domain;

import com.food.ordering.system.customer.service.CustomerServiceApplication;
import com.food.ordering.system.customer.service.dataaccess.entity.CustomerEntity;
import com.food.ordering.system.customer.service.dataaccess.repository.CustomerJpaRepository;
import com.food.ordering.system.customer.service.domain.create.CreateCustomerCommand;
import com.food.ordering.system.customer.service.domain.create.CreateCustomerResponse;
import com.food.ordering.system.customer.service.domain.event.CustomerCreatedEvent;
import com.food.ordering.system.customer.service.domain.ports.input.service.CustomerApplicationService;
import com.food.ordering.system.customer.service.domain.ports.output.message.publisher.CustomerMessagePublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@Tag("integration")
@ActiveProfiles("test")
@SpringBootTest(classes = CustomerServiceApplication.class)
@Testcontainers
class CustomerApplicationServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private CustomerApplicationService customerApplicationService;

    @Autowired
    private CustomerJpaRepository customerJpaRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private CustomerMessagePublisher customerMessagePublisher;

    @AfterEach
    void cleanUp() {
        customerJpaRepository.deleteAll();
    }

    @Test
    void createCustomerPersistsCustomerRefreshesMaterializedViewAndPublishesEvent() {
        UUID customerId = UUID.randomUUID();
        CreateCustomerCommand command = CreateCustomerCommand.builder()
                .customerId(customerId)
                .username("test_user")
                .firstName("Mario")
                .lastName("Rossi")
                .build();

        CreateCustomerResponse response = customerApplicationService.createCustomer(command);

        assertNotNull(response);
        assertEquals(customerId, response.getCustomerId());

        Optional<CustomerEntity> savedEntity = customerJpaRepository.findById(customerId);
        assertTrue(savedEntity.isPresent());
        assertEquals("test_user", savedEntity.get().getUsername());
        assertEquals("Mario", savedEntity.get().getFirstName());
        assertEquals("Rossi", savedEntity.get().getLastName());

        Integer viewCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM customer.order_customer_m_view WHERE id = ?",
                Integer.class,
                customerId
        );
        assertEquals(1, viewCount);

        verify(customerMessagePublisher).publish(any(CustomerCreatedEvent.class));
    }
}