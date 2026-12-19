package com.example.springapp.api.dto;

import com.example.springapp.model.Transaction;
import com.example.springapp.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(Long id, String accountNumber, TransactionType type, BigDecimal amount,
                                  BigDecimal balanceAfter, String description, Instant createdAt) {

    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(t.getId(), t.getAccount().getAccountNumber(), t.getType(),
                t.getAmount(), t.getBalanceAfter(), t.getDescription(), t.getCreatedAt());
    }
}
