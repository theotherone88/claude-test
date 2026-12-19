package com.example.springapp.service;

import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Customer;
import com.example.springapp.repository.CustomerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
            throw new ConflictException("A customer with email " + email + " already exists");
        }
        return customers.save(new Customer(firstName, lastName, email));
    }

    public Customer getCustomer(Long id) {
        return customers.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }

    public Page<Customer> listCustomers(Pageable pageable) {
        return customers.findAll(pageable);
    }

    @Transactional
    public Customer update(Long id, String firstName, String lastName, String email) {
        Customer customer = getCustomer(id);
        if (!customer.getEmail().equalsIgnoreCase(email) && customers.existsByEmail(email)) {
            throw new ConflictException("A customer with email " + email + " already exists");
        }
        customer.setFirstName(firstName);
        customer.setLastName(lastName);
        customer.setEmail(email);
        return customer; // saved automatically when the transaction commits
    }

    /**
     * Deleting a customer would cascade to their accounts and wipe transaction history,
     * so it is only allowed for customers who never opened an account.
     */
    @Transactional
    public void delete(Long id) {
        Customer customer = getCustomer(id);
        if (!customer.getAccounts().isEmpty()) {
            throw new ConflictException(
                    "Customer " + id + " has accounts; close them instead of deleting the customer");
        }
        customers.delete(customer);
    }
}
