package com.example.springapp.service;

import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Account;
import com.example.springapp.model.Customer;
import com.example.springapp.model.Transaction;
import com.example.springapp.repository.AccountRepository;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/** Collects the data for a customer's account statement over a period. */
@Service
@Transactional(readOnly = true)
public class StatementService {

    private final CustomerRepository customers;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final ZoneId zone;
    private final Clock clock;

    public StatementService(CustomerRepository customers,
                            AccountRepository accounts,
                            TransactionRepository transactions,
                            @Value("${bankapp.statement.time-zone:UTC}") ZoneId zone) {
        this.customers = customers;
        this.accounts = accounts;
        this.transactions = transactions;
        this.zone = zone;
        this.clock = Clock.system(zone);
    }

    /**
     * @param from first day to include; null means the day the customer registered
     * @param to   last day to include; null means today
     */
    public CustomerStatement build(Long customerId, LocalDate from, LocalDate to) {
        Customer customer = customers.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));

        LocalDate today = LocalDate.now(clock);
        LocalDate end = to != null ? to : today;
        LocalDate start = from != null ? from : LocalDate.ofInstant(customer.getCreatedAt(), zone);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("'from' (" + start + ") must not be after 'to' (" + end + ")");
        }

        Instant startAt = start.atStartOfDay(zone).toInstant();
        Instant endAt = end.plusDays(1).atStartOfDay(zone).toInstant(); // exclusive: covers the whole last day

        List<CustomerStatement.AccountSection> sections = accounts.findByOwnerId(customerId).stream()
                .sorted(Comparator.comparing(Account::getCreatedAt).thenComparing(Account::getId))
                .map(account -> section(account, startAt, endAt))
                .toList();

        return new CustomerStatement(customer.getId(),
                customer.getFirstName() + " " + customer.getLastName(),
                customer.getEmail(), start, end, zone, clock.instant(), sections);
    }

    private CustomerStatement.AccountSection section(Account account, Instant startAt, Instant endAt) {
        BigDecimal opening = balanceBefore(account, startAt);
        List<CustomerStatement.Line> lines = transactions.findStatementLines(account.getId(), startAt, endAt).stream()
                .map(t -> new CustomerStatement.Line(t.getCreatedAt(), t.getType(), t.getDescription(),
                        t.getAmount(), t.getBalanceAfter()))
                .toList();
        BigDecimal closing = lines.isEmpty() ? opening : lines.getLast().balanceAfter();
        return new CustomerStatement.AccountSection(account.getAccountNumber(), account.getType(),
                account.getCurrency(), account.getStatus(), opening, closing, lines);
    }

    private BigDecimal balanceBefore(Account account, Instant moment) {
        return transactions.findFirstByAccountIdAndCreatedAtBeforeOrderByCreatedAtDescIdDesc(account.getId(), moment)
                .map(Transaction::getBalanceAfter)
                .orElse(BigDecimal.ZERO.setScale(2));
    }
}
