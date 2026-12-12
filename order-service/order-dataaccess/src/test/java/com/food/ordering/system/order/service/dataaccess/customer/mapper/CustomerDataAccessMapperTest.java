package com.food.ordering.system.order.service.dataaccess.customer.mapper;

import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.order.service.dataaccess.customer.entity.CustomerEntity;
import com.food.ordering.system.order.service.domain.entity.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomerDataAccessMapperTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final String USERNAME = "jdoe";
    private static final String FIRST_NAME = "John";
    private static final String LAST_NAME = "Doe";

    private CustomerDataAccessMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CustomerDataAccessMapper();
    }

    @Test
    @DisplayName("Maps CustomerEntity to Customer domain entity")
    void shouldMapCustomerEntityToCustomer() {
        CustomerEntity entity = CustomerEntity.builder()
                .id(CUSTOMER_ID)
                .username(USERNAME)
                .firstName(FIRST_NAME)
                .lastName(LAST_NAME)
                .build();

        Customer customer = mapper.customerEntityToCustomer(entity);

        assertEquals(new CustomerId(CUSTOMER_ID), customer.getId());
        assertEquals(USERNAME, customer.getUsername());
        assertEquals(FIRST_NAME, customer.getFirstName());
        assertEquals(LAST_NAME, customer.getLastName());
    }

    @Test
    @DisplayName("Maps Customer domain entity to CustomerEntity")
    void shouldMapCustomerToCustomerEntity() {
        Customer customer = new Customer(new CustomerId(CUSTOMER_ID), USERNAME, FIRST_NAME, LAST_NAME);

        CustomerEntity entity = mapper.customerToCustomerEntity(customer);

        assertEquals(CUSTOMER_ID, entity.getId());
        assertEquals(USERNAME, entity.getUsername());
        assertEquals(FIRST_NAME, entity.getFirstName());
        assertEquals(LAST_NAME, entity.getLastName());
    }
}