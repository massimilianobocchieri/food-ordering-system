package com.food.ordering.system.order.service.dataaccess.customer.adapter;

import com.food.ordering.system.domain.valueobject.CustomerId;
import com.food.ordering.system.order.service.dataaccess.customer.entity.CustomerEntity;
import com.food.ordering.system.order.service.dataaccess.customer.mapper.CustomerDataAccessMapper;
import com.food.ordering.system.order.service.dataaccess.customer.repository.CustomerJpaRepository;
import com.food.ordering.system.order.service.domain.entity.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerRepositoryImplTest {

    private static final UUID CUSTOMER_UUID = UUID.randomUUID();

    @Mock
    private CustomerJpaRepository customerJpaRepository;

    @Mock
    private CustomerDataAccessMapper customerDataAccessMapper;

    private CustomerRepositoryImpl customerRepository;

    @BeforeEach
    void setUp() {
        customerRepository = new CustomerRepositoryImpl(customerJpaRepository, customerDataAccessMapper);
    }

    @Test
    @DisplayName("Finds and maps Customer when present in JPA repository")
    void shouldFindCustomerWhenPresent() {
        CustomerEntity entity = CustomerEntity.builder().id(CUSTOMER_UUID).build();
        Customer expectedCustomer = new Customer(new CustomerId(CUSTOMER_UUID), "jdoe", "John", "Doe");

        when(customerJpaRepository.findById(CUSTOMER_UUID)).thenReturn(Optional.of(entity));
        when(customerDataAccessMapper.customerEntityToCustomer(entity)).thenReturn(expectedCustomer);

        Optional<Customer> result = customerRepository.findCustomer(CUSTOMER_UUID);

        assertTrue(result.isPresent());
        assertEquals(expectedCustomer, result.get());
        verify(customerDataAccessMapper).customerEntityToCustomer(entity);
    }

    @Test
    @DisplayName("Returns empty Optional when Customer is not found")
    void shouldReturnEmptyWhenCustomerNotFound() {
        when(customerJpaRepository.findById(CUSTOMER_UUID)).thenReturn(Optional.empty());

        Optional<Customer> result = customerRepository.findCustomer(CUSTOMER_UUID);

        assertTrue(result.isEmpty());
        verifyNoInteractions(customerDataAccessMapper);
    }

    @Test
    @DisplayName("Maps Customer to entity, saves via JPA repository, and maps back to Customer")
    void shouldSaveAndReturnMappedCustomer() {
        Customer inputCustomer = new Customer(new CustomerId(CUSTOMER_UUID), "jdoe", "John", "Doe");
        CustomerEntity mappedEntity = CustomerEntity.builder().id(CUSTOMER_UUID).build();
        CustomerEntity savedEntity = CustomerEntity.builder().id(CUSTOMER_UUID).build();
        Customer expectedCustomer = new Customer(new CustomerId(CUSTOMER_UUID), "jdoe", "John", "Doe");

        when(customerDataAccessMapper.customerToCustomerEntity(inputCustomer)).thenReturn(mappedEntity);
        when(customerJpaRepository.save(mappedEntity)).thenReturn(savedEntity);
        when(customerDataAccessMapper.customerEntityToCustomer(savedEntity)).thenReturn(expectedCustomer);

        Customer result = customerRepository.save(inputCustomer);

        assertEquals(expectedCustomer, result);
        verify(customerJpaRepository).save(mappedEntity);
    }
}