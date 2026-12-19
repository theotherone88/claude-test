package com.example.springapp.model;

import com.example.springapp.exception.AccountClosedException;
import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.InsufficientFundsException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 34) // 34 = max IBAN length
    private String accountNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountType type;

    /** Money is always BigDecimal, never double, to avoid rounding errors. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    /** ISO 4217 currency code, e.g. EUR. */
    @Column(nullable = false, length = 3)
    private String currency;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer owner;

    @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<Transaction> transactions = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Optimistic locking: stops two concurrent updates from silently overwriting the balance. */
    @Version
    private Long version;

    /** Accounts are closed rather than deleted, so their transaction history is kept. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AccountStatus status = AccountStatus.OPEN;

    protected Account() {
        // required by JPA
    }

    Account(String accountNumber, AccountType type, String currency, Customer owner) {
        this.accountNumber = accountNumber;
        this.type = type;
        this.currency = currency;
        this.owner = owner;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Transaction deposit(BigDecimal amount, String description) {
        return credit(TransactionType.DEPOSIT, amount, description, null);
    }

    public Transaction withdraw(BigDecimal amount, String description) {
        return debit(TransactionType.WITHDRAWAL, amount, description, null);
    }

    /**
     * Moves money from this account to {@code target}. Validates everything before
     * changing either balance, so a rejected transfer leaves both accounts untouched.
     */
    public TransferResult transferTo(Account target, BigDecimal amount, String description) {
        if (target == null) {
            throw new IllegalArgumentException("Target account is required");
        }
        if (this == target || accountNumber.equals(target.accountNumber)) {
            throw new IllegalArgumentException("Cannot transfer to the same account");
        }
        if (!currency.equals(target.currency)) {
            throw new IllegalArgumentException(
                    "Currency mismatch: " + currency + " -> " + target.currency);
        }
        Transaction out = debit(TransactionType.TRANSFER_OUT, amount, description, target);
        Transaction in = target.credit(TransactionType.TRANSFER_IN, amount, description, this);
        return new TransferResult(out, in);
    }

    /** Closes the account. Only allowed once the balance is zero, so no money is stranded. */
    public void close() {
        requireOpen();
        if (balance.signum() != 0) {
            throw new ConflictException(
                    "Account " + accountNumber + " still holds " + balance + " " + currency);
        }
        status = AccountStatus.CLOSED;
    }

    public boolean isOpen() {
        return status == AccountStatus.OPEN;
    }

    private void requireOpen() {
        if (!isOpen()) {
            throw new AccountClosedException(accountNumber);
        }
    }

    private Transaction credit(TransactionType type, BigDecimal amount, String description, Account counterparty) {
        requireOpen();
        requirePositive(amount);
        balance = balance.add(amount);
        return record(type, amount, description, counterparty);
    }

    private Transaction debit(TransactionType type, BigDecimal amount, String description, Account counterparty) {
        requireOpen();
        requirePositive(amount);
        if (balance.compareTo(amount) < 0) {
            throw new InsufficientFundsException(accountNumber);
        }
        balance = balance.subtract(amount);
        return record(type, amount, description, counterparty);
    }

    private Transaction record(TransactionType type, BigDecimal amount, String description, Account counterparty) {
        Transaction tx = new Transaction(this, type, amount, balance, description, counterparty);
        transactions.add(tx);
        return tx;
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
    }

    public Long getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public AccountType getType() { return type; }
    public BigDecimal getBalance() { return balance; }
    public String getCurrency() { return currency; }
    public Customer getOwner() { return owner; }
    public List<Transaction> getTransactions() { return Collections.unmodifiableList(transactions); }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
    public AccountStatus getStatus() { return status; }
}
