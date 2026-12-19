package com.example.springapp.service;

import com.example.springapp.exception.FieldValidationException;
import com.example.springapp.model.Account;
import com.example.springapp.model.Payee;
import com.example.springapp.model.Transaction;
import com.example.springapp.model.TransactionType;
import com.example.springapp.repository.AccountRepository;
import com.example.springapp.repository.PayeeRepository;
import com.example.springapp.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Builds a customer's {@link Insights} from their accounts' transactions. Read-only. */
@Service
@Transactional(readOnly = true)
public class InsightsService {

    public static final int MAX_MONTHS = 24;
    static final int TOP_PAYEES = 5;

    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final PayeeRepository payees;
    private final ZoneId zone;
    private final Clock clock;

    public InsightsService(AccountRepository accounts, TransactionRepository transactions, PayeeRepository payees,
                           @Value("${bankapp.statement.time-zone:UTC}") ZoneId zone) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.payees = payees;
        this.zone = zone;
        this.clock = Clock.system(zone);
    }

    /**
     * @param months   how many calendar months to cover, this one included (1 to {@link #MAX_MONTHS})
     * @param currency which currency to report on; null means the one most of the customer's accounts use
     */
    public Insights build(Long customerId, int months, String currency) {
        if (months < 1 || months > MAX_MONTHS) {
            throw new FieldValidationException("months", "Must be between 1 and " + MAX_MONTHS);
        }
        List<Account> owned = accounts.findByOwnerId(customerId);

        // most-used currency first, then alphabetical
        Map<String, Long> perCurrency = owned.stream()
                .collect(Collectors.groupingBy(Account::getCurrency, TreeMap::new, Collectors.counting()));
        List<String> currencies = perCurrency.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).toList();
        String chosen = currency != null ? currency.toUpperCase() : currencies.isEmpty() ? null : currencies.getFirst();
        if (currency != null && !perCurrency.containsKey(chosen)) {
            throw new FieldValidationException("currency", "You have no account in " + currency);
        }

        LocalDate today = LocalDate.now(clock);
        YearMonth first = YearMonth.from(today).minusMonths(months - 1L);
        LocalDate from = first.atDay(1);
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = today.plusDays(1).atStartOfDay(zone).toInstant();

        List<Account> inCurrency = owned.stream().filter(a -> a.getCurrency().equals(chosen))
                .sorted(Comparator.comparing(Account::getType).thenComparing(Account::getAccountNumber)).toList();
        List<Transaction> lines = inCurrency.isEmpty() ? List.of()
                : transactions.findForInsights(inCurrency.stream().map(Account::getId).toList(), start, end);

        return new Insights(chosen, currencies, from, today,
                monthFlows(customerId, first, months, lines),
                balances(inCurrency, lines, from, start),
                topPayees(customerId, lines));
    }

    private List<Insights.MonthFlow> monthFlows(Long customerId, YearMonth first, int months, List<Transaction> lines) {
        Map<YearMonth, BigDecimal[]> byMonth = new LinkedHashMap<>();
        for (int i = 0; i < months; i++) {
            byMonth.put(first.plusMonths(i), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (Transaction t : lines) {
            if (isBetweenOwnAccounts(t, customerId)) continue;
            BigDecimal[] sums = byMonth.get(YearMonth.from(t.getCreatedAt().atZone(zone)));
            int slot = switch (t.getType()) {
                case DEPOSIT, TRANSFER_IN -> 0;
                case WITHDRAWAL, TRANSFER_OUT -> 1;
            };
            sums[slot] = sums[slot].add(t.getAmount());
        }
        return byMonth.entrySet().stream().map(e -> {
            BigDecimal in = e.getValue()[0], out = e.getValue()[1];
            return new Insights.MonthFlow(e.getKey().toString(), in, out, in.subtract(out));
        }).toList();
    }

    /**
     * Each account's balance at the end of every day with activity, after an opening point: the balance at the end of
     * the day before the period (or 0 on the day before the account was opened, if later). Closed accounts with
     * nothing in the period are left out.
     */
    private List<Insights.BalanceSeries> balances(List<Account> inCurrency, List<Transaction> lines,
                                                  LocalDate from, Instant start) {
        Map<Long, List<Transaction>> byAccount = lines.stream()
                .collect(Collectors.groupingBy(t -> t.getAccount().getId()));
        List<Insights.BalanceSeries> result = new ArrayList<>();
        for (Account a : inCurrency) {
            List<Transaction> own = byAccount.getOrDefault(a.getId(), List.of());
            if (!a.isOpen() && own.isEmpty()) continue;

            LocalDate opened = LocalDate.ofInstant(a.getCreatedAt(), zone);
            BigDecimal opening = transactions.findFirstByAccountIdAndCreatedAtBeforeOrderByCreatedAtDescIdDesc(a.getId(), start)
                    .map(Transaction::getBalanceAfter).orElse(BigDecimal.ZERO);
            // later entries of a day overwrite earlier ones, leaving the day's closing balance
            Map<LocalDate, BigDecimal> points = new TreeMap<>();
            points.put((opened.isAfter(from) ? opened : from).minusDays(1), opening);
            for (Transaction t : own) {
                points.put(LocalDate.ofInstant(t.getCreatedAt(), zone), t.getBalanceAfter());
            }
            result.add(new Insights.BalanceSeries(a.getAccountNumber(), a.getType(), a.isOpen(),
                    points.entrySet().stream().map(e -> new Insights.BalancePoint(e.getKey(), e.getValue())).toList()));
        }
        return result;
    }

    private List<Insights.TopPayee> topPayees(Long customerId, List<Transaction> lines) {
        Map<Long, Payee> saved = payees.findAllForCustomer(customerId).stream()
                .collect(Collectors.toMap(p -> p.getAccount().getId(), Function.identity()));
        record Sum(Account account, BigDecimal total, int count) {}
        Map<Long, Sum> sums = new LinkedHashMap<>();
        for (Transaction t : lines) {
            if (t.getType() != TransactionType.TRANSFER_OUT
                    || t.getCounterparty() == null || isBetweenOwnAccounts(t, customerId)) continue;
            Account to = t.getCounterparty();
            sums.merge(to.getId(), new Sum(to, t.getAmount(), 1),
                    (a, b) -> new Sum(a.account(), a.total().add(b.total()), a.count() + b.count()));
        }
        return sums.values().stream()
                .sorted(Comparator.comparing(Sum::total).reversed()
                        .thenComparing(s -> s.account().getAccountNumber()))
                .limit(TOP_PAYEES)
                .map(s -> {
                    Payee p = saved.get(s.account().getId());
                    String name = p != null ? p.getNickname()
                            : s.account().getOwner().getFirstName() + " " + s.account().getOwner().getLastName();
                    return new Insights.TopPayee(s.account().getAccountNumber(), name, p != null, s.total(), s.count());
                })
                .toList();
    }

    private static boolean isBetweenOwnAccounts(Transaction t, Long customerId) {
        return t.getCounterparty() != null && Objects.equals(t.getCounterparty().getOwner().getId(), customerId);
    }
}
