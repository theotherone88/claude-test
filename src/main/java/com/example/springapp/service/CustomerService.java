package com.example.springapp.service;

import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.FieldValidationException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Customer;
import com.example.springapp.model.CustomerProfile;
import com.example.springapp.model.Role;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.PayeeRepository;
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
    private final PayeeRepository payees;
    private final DocumentService documents;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(CustomerRepository customers, PayeeRepository payees, DocumentService documents,
                           PasswordEncoder passwordEncoder) {
        this.customers = customers;
        this.payees = payees;
        this.documents = documents;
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

    /** Sets a new password after checking the current one. */
    @Transactional
    public void changePassword(Long id, String currentPassword, String newPassword) {
        Customer customer = getCustomer(id);
        requirePassword(customer, currentPassword);
        if (passwordEncoder.matches(newPassword, customer.getPasswordHash())) {
            throw new FieldValidationException("newPassword", "must differ from your current password");
        }
        customer.setPasswordHash(passwordEncoder.encode(newPassword));
    }

    /** Changes the login email after checking the password; the new email must be free. */
    @Transactional
    public Customer changeEmail(Long id, String currentPassword, String email) {
        Customer customer = getCustomer(id);
        requirePassword(customer, currentPassword);
        String normalized = normalizeEmail(email);
        if (customer.getEmail().equals(normalized)) {
            throw new FieldValidationException("email", "is already your email");
        }
        if (customers.existsByEmail(normalized)) {
            throw new ConflictException("A customer with email " + normalized + " already exists");
        }
        customer.setEmail(normalized);
        return customer;
    }

    private void requirePassword(Customer customer, String password) {
        if (!passwordEncoder.matches(password, customer.getPasswordHash())) {
            throw new FieldValidationException("currentPassword", "is not correct");
        }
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
        payees.deleteAllForCustomer(id); // their saved payees and documents go with them
        documents.deleteAll(id);
        customers.delete(customer);
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
