package com.food.ordering.system.customer.service.domain;

import com.food.ordering.system.customer.service.domain.create.CreateCustomerCommand;
import com.food.ordering.system.customer.service.domain.entity.Customer;
import com.food.ordering.system.customer.service.domain.event.CustomerCreatedEvent;
import com.food.ordering.system.customer.service.domain.exception.CustomerDomainException;
import com.food.ordering.system.customer.service.domain.mapper.CustomerDataMapper;
import com.food.ordering.system.customer.service.domain.ports.output.repository.CustomerRepository;
import com.food.ordering.system.domain.valueobject.CustomerId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZonedDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerCreateCommandHandlerTest {

    @Mock
    private CustomerDomainService customerDomainService;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private CustomerDataMapper customerDataMapper;

    private CustomerCreateCommandHandler handler;

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        handler = new CustomerCreateCommandHandler(
                customerDomainService,
                customerRepository,
                customerDataMapper
        );
    }

    @Test
    void createCustomerPersistsCustomerAndReturnsCreatedEvent() {
        CreateCustomerCommand command = buildCommand();
        Customer customer = new Customer(new CustomerId(CUSTOMER_ID), "test_user", "Mario", "Rossi");
        CustomerCreatedEvent expectedEvent = new CustomerCreatedEvent(customer, ZonedDateTime.now());

        when(customerDataMapper.customerCommandToCustomer(command)).thenReturn(customer);
        when(customerDomainService.validateAndInitiateCustomer(customer)).thenReturn(expectedEvent);
        when(customerRepository.createCustomer(customer)).thenReturn(customer);

        CustomerCreatedEvent result = handler.createCustomer(command);

        assertSame(expectedEvent, result);
        verify(customerRepository).createCustomer(customer);
    }

    @Test
    void createCustomerThrowsCustomerDomainExceptionWhenRepositoryReturnsNull() {
        CreateCustomerCommand command = buildCommand();
        Customer customer = new Customer(new CustomerId(CUSTOMER_ID), "test_user", "Mario", "Rossi");
        CustomerCreatedEvent event = new CustomerCreatedEvent(customer, ZonedDateTime.now());

        when(customerDataMapper.customerCommandToCustomer(command)).thenReturn(customer);
        when(customerDomainService.validateAndInitiateCustomer(customer)).thenReturn(event);
        when(customerRepository.createCustomer(customer)).thenReturn(null);

        assertThrows(CustomerDomainException.class, () -> handler.createCustomer(command));
    }

    private static CreateCustomerCommand buildCommand() {
        return CreateCustomerCommand.builder()
                .customerId(CUSTOMER_ID)
                .username("test_user")
                .firstName("Mario")
                .lastName("Rossi")
                .build();
    }
}