package com.example.springapp.service;

import com.example.springapp.model.AccountType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A summary of where a customer's money came from and went, in one currency over the last few months.
 * Moves between the customer's own accounts are left out of money in, money out and top payees:
 * they are neither income nor spending.
 *
 * @param currency   the currency everything here is in
 * @param currencies every currency the customer holds an account in, for switching
 */
public record Insights(String currency, List<String> currencies, LocalDate from, LocalDate to,
                       List<MonthFlow> months, List<BalanceSeries> balances, List<TopPayee> topPayees) {

    /** @param month as yyyy-MM */
    public record MonthFlow(String month, BigDecimal moneyIn, BigDecimal moneyOut, BigDecimal net) {}

    /** One account's balance at the end of the day before the period (or before it opened) and of each day it changed. */
    public record BalanceSeries(String accountNumber, AccountType type, boolean open, List<BalancePoint> points) {}

    public record BalancePoint(LocalDate date, BigDecimal balance) {}

    /**
     * Another customer's account the customer sent money to.
     *
     * @param name  the payee nickname if the customer saved one, otherwise the owner's name
     * @param saved whether the account is one of the customer's saved payees
     */
    public record TopPayee(String accountNumber, String name, boolean saved, BigDecimal total, int count) {}
}
