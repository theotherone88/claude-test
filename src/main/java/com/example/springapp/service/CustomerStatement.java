package com.example.springapp.service;

import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Everything printed on a customer's statement, read inside one transaction so the
 * PDF can be rendered afterwards without touching JPA entities.
 *
 * @param from first day of the period (inclusive)
 * @param to   last day of the period (inclusive)
 */
public record CustomerStatement(Long customerId,
                                String customerName,
                                String email,
                                LocalDate from,
                                LocalDate to,
                                ZoneId zone,
                                Instant generatedAt,
                                List<AccountSection> accounts) {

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
