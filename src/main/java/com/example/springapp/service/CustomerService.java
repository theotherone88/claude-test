package com.example.springapp.service;

import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Customer;
import com.example.springapp.model.CustomerProfile;
import com.example.springapp.model.Role;
import com.example.springapp.repository.CustomerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(CustomerRepository customers, PasswordEncoder passwordEncoder) {
        this.customers = customers;
        this.passwordEncoder = passwordEncoder;
    }

    /** Self-service sign-up: always creates a plain customer, never an admin. */
    @Transactional
    public Customer register(String firstName, String lastName, String email, String rawPassword) {
        return create(firstName, lastName, email, rawPassword, Role.CUSTOMER);
    }

    @Transactional
    public Customer create(String firstName, String lastName, String email, String rawPassword, Role role) {
        String normalized = normalizeEmail(email);
        if (customers.existsByEmail(normalized)) {
            throw new ConflictException("A customer with email " + normalized + " already exists");
        }
        return customers.save(new Customer(firstName, lastName, normalized, passwordEncoder.encode(rawPassword), role));
    }

    public boolean emailTaken(String email) {
        return customers.existsByEmail(normalizeEmail(email));
    }

    public Customer getCustomer(Long id) {
        return customers.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }

    public Page<Customer> listCustomers(Pageable pageable) {
        return customers.findAll(pageable);
    }

    @Transactional
    public Customer update(Long id, String firstName, String lastName, String email, CustomerProfile profile) {
        Customer customer = getCustomer(id);
        String normalized = normalizeEmail(email);
        if (!customer.getEmail().equals(normalized) && customers.existsByEmail(normalized)) {
            throw new ConflictException("A customer with email " + normalized + " already exists");
        }
        customer.setFirstName(firstName);
        customer.setLastName(lastName);
        customer.setEmail(normalized);
        customer.setProfile(profile);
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

    public static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
