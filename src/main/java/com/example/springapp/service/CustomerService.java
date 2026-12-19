package com.example.springapp.service;

import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Customer;
import com.example.springapp.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional
    public Customer register(String firstName, String lastName, String email) {
        if (customers.existsByEmail(email)) {
            throw new IllegalArgumentException("A customer with email " + email + " already exists");
        }
        return customers.save(new Customer(firstName, lastName, email));
    }

    public Customer getCustomer(Long id) {
        return customers.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }
}
