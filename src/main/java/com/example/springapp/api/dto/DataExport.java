package com.example.springapp.api.dto;

import com.example.springapp.model.CardStatus;
import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.DocumentCategory;
import com.example.springapp.model.Role;
import com.example.springapp.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the bank stores about one customer, for "Download my data" (GDPR Art. 15 and 20).
 * Never contains the password, not even its hash.
 */
public record DataExport(Instant exportedAt, Person customer, List<ExportedAccount> accounts, List<ExportedCard> cards,
                         List<ExportedPayee> payees, List<ExportedDocument> documents) {

    public record Person(Long id, String firstName, String lastName, String email, Role role,
                         String street, String postalCode, String city, String country, String occupation,
                         Instant registeredAt) {
    }

    public record ExportedAccount(String accountNumber, AccountType type, String currency, AccountStatus status,
                                  BigDecimal balance, Instant openedAt, List<ExportedTransaction> transactions) {
    }

    /** {@code counterpartyAccountNumber} is the other account of a transfer, null for deposits and withdrawals. */
    public record ExportedTransaction(Long id, Instant createdAt, TransactionType type, BigDecimal amount,
                                      BigDecimal balanceAfter, String description, String counterpartyAccountNumber) {
    }

    /** Only the last four digits: the bank keeps no full card numbers. */
    public record ExportedCard(String last4, String accountNumber, String cardholderName, int expiryMonth,
                               int expiryYear, CardStatus status, Instant issuedAt, Instant lostAt) {
    }

    public record ExportedPayee(String nickname, String accountNumber, Instant savedAt) {
    }

    /** A document's details; the files themselves are on the Documents page, where they were uploaded. */
    public record ExportedDocument(Long id, String title, String description, DocumentCategory category,
                                   LocalDate documentDate, String filename, String contentType, long size,
                                   Instant uploadedAt) {
    }
}
