package com.example.springapp.service;

import com.example.springapp.exception.AccountNotFoundException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Account;
import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.Customer;
import com.example.springapp.model.Role;
import com.example.springapp.model.Transaction;
import com.example.springapp.model.TransferResult;
import com.example.springapp.repository.AccountRepository;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.TransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.Set;

/**
 * Every write method runs in one database transaction: if anything fails part-way,
 * all of its changes are rolled back. Balance changes themselves live in {@link Account},
 * so this class only loads accounts, calls the domain methods and lets JPA save the result.
 */
@Service
@Transactional(readOnly = true)
public class AccountService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accounts;
    private final CustomerRepository customers;
    private final TransactionRepository transactions;

    public AccountService(AccountRepository accounts,
                          CustomerRepository customers,
                          TransactionRepository transactions) {
        this.accounts = accounts;
        this.customers = customers;
        this.transactions = transactions;
    }

    @Transactional
    public Account openAccount(Long customerId, AccountType type, String currency) {
        Customer customer = customers.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
        Account account = customer.openAccount(newAccountNumber(), type, currency);
        return accounts.save(account);
    }

    @Transactional
    public Transaction deposit(String accountNumber, BigDecimal amount, String description) {
        return getAccount(accountNumber).deposit(amount, description);
    }

    @Transactional
    public Transaction withdraw(String accountNumber, BigDecimal amount, String description) {
        return getAccount(accountNumber).withdraw(amount, description);
    }

    /**
     * Debits {@code from} and credits {@code to} atomically: either both balances change
     * and both ledger entries are written, or nothing is. If another request changes
     * either account at the same time, the {@code @Version} check fails the commit
     * with an optimistic-locking exception instead of losing an update.
     */
    @Transactional
    public TransferResult transfer(String fromAccountNumber, String toAccountNumber,
                                   BigDecimal amount, String description) {
        Account from = getAccount(fromAccountNumber);
        Account to = getAccount(toAccountNumber);
        return from.transferTo(to, amount, description);
    }

    @Transactional
    public Account closeAccount(String accountNumber) {
        Account account = getAccount(accountNumber);
        account.close();
        return account;
    }

    public Account getAccount(String accountNumber) {
        return accounts.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    public List<Account> getAccountsOf(Long customerId) {
        if (!customers.existsById(customerId)) {
            throw new CustomerNotFoundException(customerId);
        }
        return accounts.findByOwnerId(customerId);
    }

    /** Open accounts of every other customer, to pick a transfer recipient from. */
    public List<Account> getRecipientAccounts(Long customerId) {
        return accounts.findRecipientAccounts(customerId, AccountStatus.OPEN, Role.CUSTOMER);
    }

    /** Fields a statement may be sorted by: date, amount and balance after the booking. */
    static final Set<String> STATEMENT_SORT_FIELDS = Set.of("createdAt", "amount", "balanceAfter");

    /**
     * One page of an account's entries, newest first unless {@code pageable} asks for another order.
     *
     * @param search if not blank, only entries whose description contains it (case ignored)
     * @throws IllegalArgumentException if sorted by anything but {@link #STATEMENT_SORT_FIELDS}
     */
    public Page<Transaction> getStatement(String accountNumber, String search, Pageable pageable) {
        if (!accounts.existsByAccountNumber(accountNumber)) {
            throw new AccountNotFoundException(accountNumber);
        }
        Pageable page = withStableOrder(pageable);
        return search == null || search.isBlank()
                ? transactions.findByAccountAccountNumber(accountNumber, page)
                : transactions.findByAccountAccountNumberAndDescriptionContainingIgnoreCase(accountNumber, search.strip(), page);
    }

    /**
     * Allows only {@link #STATEMENT_SORT_FIELDS} (others could sort by e.g. the owner's data), defaults
     * to newest first, and adds the id as tiebreaker so equal values keep the same order across pages.
     */
    private static Pageable withStableOrder(Pageable pageable) {
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!STATEMENT_SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Cannot sort by '" + order.getProperty()
                        + "'; use one of " + STATEMENT_SORT_FIELDS);
            }
        }
        if (sort.isUnsorted()) sort = Sort.by(Sort.Direction.DESC, "createdAt");
        Sort.Direction tiebreak = sort.iterator().next().getDirection();
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort.and(Sort.by(tiebreak, "id")));
    }

    /** A random 10-digit number. Placeholder: not a real IBAN. */
    private String newAccountNumber() {
        String number;
        do {
            number = String.format("%010d", RANDOM.nextLong(10_000_000_000L));
        } while (accounts.existsByAccountNumber(number));
        return number;
    }
}
