package com.example.springapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * An account a customer sends money to often, saved under a nickname of their choosing.
 * Each customer can save a given account only once.
 */
@Entity
@Table(name = "payees", uniqueConstraints = @UniqueConstraint(columnNames = {"customer_id", "account_id"}))
public class Payee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The customer who saved this payee. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer owner;

    /** The account money goes to. Accounts are never deleted, only closed, so this always resolves. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(nullable = false, length = 100)
    private String nickname;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Payee() {
        // required by JPA
    }

    public Payee(Customer owner, Account account, String nickname) {
        this.owner = owner;
        this.account = account;
        this.nickname = nickname;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Customer getOwner() { return owner; }
    public Account getAccount() { return account; }
    public String getNickname() { return nickname; }
    public Instant getCreatedAt() { return createdAt; }
}
