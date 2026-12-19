package com.example.springapp.service;

import com.example.springapp.exception.AccountNotFoundException;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
                customer.getEmail(), addressLines(customer), customer.getOccupation(), start, end, zone, clock.instant(), sections, false);
    }

    /** Most transactions one selection statement may hold. */
    public static final int MAX_SELECTED = 500;

    /**
     * A statement of just the given transactions of one account, for example the ones a customer ticked
     * in the transaction list. The period runs from the oldest to the newest of them.
     *
     * @throws IllegalArgumentException if no ids, more than {@link #MAX_SELECTED}, or an id that is not
     *                                  a transaction of this account (another account's id counts as unknown)
     */
    public CustomerStatement buildSelection(String accountNumber, Collection<Long> ids) {
        Account account = accounts.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
        Set<Long> wanted = new LinkedHashSet<>(ids);
        if (wanted.isEmpty()) {
            throw new IllegalArgumentException("Select at least one transaction");
        }
        if (wanted.size() > MAX_SELECTED) {
            throw new IllegalArgumentException("At most " + MAX_SELECTED + " transactions per statement");
        }
        List<Transaction> found = transactions.findByAccountIdAndIdInOrderByCreatedAtAscIdAsc(account.getId(), wanted);
        if (found.size() != wanted.size()) {
            found.forEach(t -> wanted.remove(t.getId()));
            throw new IllegalArgumentException("No transactions " + wanted + " in account " + accountNumber);
        }

        List<CustomerStatement.Line> lines = found.stream().map(StatementService::line).toList();
        CustomerStatement.AccountSection section = new CustomerStatement.AccountSection(account.getAccountNumber(),
                account.getType(), account.getCurrency(), account.getStatus(),
                null, null, lines); // no opening or closing balance for a selection
        Customer owner = account.getOwner();
        return new CustomerStatement(owner.getId(), owner.getFirstName() + " " + owner.getLastName(), owner.getEmail(),
                addressLines(owner), owner.getOccupation(),
                LocalDate.ofInstant(found.getFirst().getCreatedAt(), zone),
                LocalDate.ofInstant(found.getLast().getCreatedAt(), zone),
                zone, clock.instant(), List.of(section), true);
    }

    /** "Street 1" / "10115 Berlin" / "Germany", leaving out what the customer did not give. */
    static List<String> addressLines(Customer c) {
        String town = Stream.of(c.getPostalCode(), c.getCity())
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" "));
        return Stream.of(c.getStreet(), town, c.getCountry())
                .filter(s -> s != null && !s.isBlank())
                .toList();
    }

    private static CustomerStatement.Line line(Transaction t) {
        return new CustomerStatement.Line(t.getCreatedAt(), t.getType(), t.getDescription(),
                t.getAmount(), t.getBalanceAfter());
    }

    private CustomerStatement.AccountSection section(Account account, Instant startAt, Instant endAt) {
        BigDecimal opening = balanceBefore(account, startAt);
        List<CustomerStatement.Line> lines = transactions.findStatementLines(account.getId(), startAt, endAt).stream()
                .map(StatementService::line)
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
