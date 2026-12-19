package com.example.springapp.api.dto;

import com.example.springapp.model.Account;
import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.AccountType;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(String accountNumber, AccountType type, AccountStatus status,
                              BigDecimal balance, String currency, Long ownerId, Instant createdAt) {

    public static AccountResponse from(Account a) {
        return new AccountResponse(a.getAccountNumber(), a.getType(), a.getStatus(),
                a.getBalance(), a.getCurrency(), a.getOwner().getId(), a.getCreatedAt());
    }
}
