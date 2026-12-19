package com.bank.dao;

import com.bank.model.Customer;
import com.bank.model.CustomerStatus;

import java.util.List;
import java.util.Optional;

public interface CustomerDao {

    Optional<Customer> findById(long id);

    Optional<Customer> findByUserId(long userId);

    Optional<Customer> findByCustomerNumber(String customerNumber);

    Optional<Customer> findByPhone(String phone);

    Optional<Customer> findByEmail(String email);

    List<Customer> findAll();

    List<Customer> search(String keyword);

    Customer create(Customer customer);

    Customer create(Customer customer, TransactionContext context);

    void update(Customer customer);

    void updateStatus(long customerId, CustomerStatus status);

    long countAll();

    long countActive();
}
