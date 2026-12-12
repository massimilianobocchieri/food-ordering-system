package com.food.ordering.system.customer.service.domain;

import com.food.ordering.system.customer.service.domain.entity.Customer;
import com.food.ordering.system.customer.service.domain.event.CustomerCreatedEvent;
import com.food.ordering.system.domain.valueobject.CustomerId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CustomerDomainServiceUseCaseTest {

    private CustomerDomainServiceUseCase customerDomainService;

    @BeforeEach
    void setUp() {
        customerDomainService = new CustomerDomainServiceUseCase();
    }

    @Test
    void validateAndInitiateCustomerReturnsCustomerCreatedEvent() {
        CustomerId customerId = new CustomerId(UUID.randomUUID());
        Customer customer = new Customer(customerId, "test_user", "Mario", "Rossi");

        CustomerCreatedEvent event = customerDomainService.validateAndInitiateCustomer(customer);

        assertNotNull(event);
        assertEquals(customer, event.getCustomer());
        assertNotNull(event.getCreatedAt());
    }
}