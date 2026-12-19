package com.example.springapp.service;

import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything printed on a customer's statement, read inside one transaction so the
 * PDF can be rendered afterwards without touching JPA entities.
 *
 * @param address   the customer's postal address as printed lines (street, postal code and city, country),
 *                  only the parts they gave; empty if none
 * @param occupation null if not given
 * @param from      first day of the period (inclusive)
 * @param to        last day of the period (inclusive)
 * @param selection true if this lists only transactions the customer picked, not a whole period:
 *                  then opening and closing balances mean nothing and are not printed
 */
public record CustomerStatement(Long customerId,
                                String customerName,
                                String email,
                                List<String> address,
                                String occupation,
                                LocalDate from,
                                LocalDate to,
                                ZoneId zone,
                                Instant generatedAt,
                                List<AccountSection> accounts,
                                boolean selection) {

    public record AccountSection(String accountNumber,
                                 AccountType type,
                                 String currency,
                                 AccountStatus status,
                                 BigDecimal openingBalance,
                                 BigDecimal closingBalance,
                                 List<Line> lines) {

        public BigDecimal moneyIn() {
            return lines.stream().filter(Line::isCredit).map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        public BigDecimal moneyOut() {
            return lines.stream().filter(l -> !l.isCredit()).map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        /**
         * Money out grouped by description (case and surrounding spaces ignored), largest first.
         * Entries without a description are grouped by their type ("Withdrawal", "Transfer out").
         * When there are more than {@code maxSlices} groups, the smallest are folded into one "Other" slice,
         * so the result never has more than {@code maxSlices} entries.
         */
        public List<Slice> outgoings(int maxSlices) {
            if (maxSlices < 2) throw new IllegalArgumentException("maxSlices must be at least 2");
            Map<String, String> labels = new LinkedHashMap<>();
            Map<String, BigDecimal> sums = new LinkedHashMap<>();
            for (Line line : lines) {
                if (line.isCredit()) continue;
                String label = line.description() == null || line.description().isBlank()
                        ? typeLabel(line.type())
                        : line.description().strip();
                String key = label.toLowerCase(Locale.ROOT);
                labels.putIfAbsent(key, label);
                sums.merge(key, line.amount(), BigDecimal::add);
            }
            List<Slice> sorted = sums.entrySet().stream()
                    .map(e -> new Slice(labels.get(e.getKey()), e.getValue()))
                    .sorted(Comparator.comparing(Slice::amount).reversed())
                    .toList();
            if (sorted.size() <= maxSlices) return sorted;
            List<Slice> result = new ArrayList<>(sorted.subList(0, maxSlices - 1));
            BigDecimal rest = sorted.subList(maxSlices - 1, sorted.size()).stream()
                    .map(Slice::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(new Slice(OTHER, rest));
            return result;
        }

        private static String typeLabel(TransactionType type) {
            String s = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }

    /** Label of the slice that collects the smallest outgoings. */
    public static final String OTHER = "Other";

    /** One part of an account's outgoings. */
    public record Slice(String label, BigDecimal amount) {
    }

    /** One ledger entry. {@code amount} is always positive; the type says which way it went. */
    public record Line(Instant at,
                       TransactionType type,
                       String description,
                       BigDecimal amount,
                       BigDecimal balanceAfter) {

        public boolean isCredit() {
            return type == TransactionType.DEPOSIT || type == TransactionType.TRANSFER_IN;
        }
    }
}
