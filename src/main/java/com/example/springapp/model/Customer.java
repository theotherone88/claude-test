package com.example.springapp.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    /** Also the login name; always stored lower-case. */
    @Column(nullable = false, unique = true)
    private String email;

    /** Encoded with the app's PasswordEncoder (BCrypt); the plain password is never stored. */
    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.CUSTOMER;

    // postal address and occupation: optional, filled in by the customer after sign-up
    @Column(length = 200)
    private String street;

    @Column(length = 20)
    private String postalCode;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String country;

    @Column(length = 100)
    private String occupation;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Account> accounts = new ArrayList<>();

    protected Customer() {
        // required by JPA
    }

    public Customer(String firstName, String lastName, String email, String passwordHash, Role role) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    /** Opens a new account for this customer and keeps both sides of the relationship in sync. */
    public Account openAccount(String accountNumber, AccountType type, String currency) {
        Account account = new Account(accountNumber, type, currency, this);
        accounts.add(account);
        return account;
    }

    public Long getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public Instant getCreatedAt() { return createdAt; }
    public List<Account> getAccounts() { return Collections.unmodifiableList(accounts); }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public String getStreet() { return street; }
    public String getPostalCode() { return postalCode; }
    public String getCity() { return city; }
    public String getCountry() { return country; }
    public String getOccupation() { return occupation; }

    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setEmail(String email) { this.email = email; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    /** Sets address and occupation together; blank values are stored as null (not given). */
    public void setProfile(CustomerProfile profile) {
        this.street = blankToNull(profile.street());
        this.postalCode = blankToNull(profile.postalCode());
        this.city = blankToNull(profile.city());
        this.country = blankToNull(profile.country());
        this.occupation = blankToNull(profile.occupation());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
