package com.example.springapp.service;

import com.example.springapp.exception.AccountNotFoundException;
import com.example.springapp.exception.InsufficientFundsException;
import com.example.springapp.model.Account;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.Customer;
import com.example.springapp.model.TransactionType;
import com.example.springapp.model.TransferResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional // each test is rolled back afterwards
class AccountServiceTests {

    @Autowired CustomerService customerService;
    @Autowired AccountService accountService;

    Account alice;
    Account bob;

    @BeforeEach
    void setUp() {
        Customer a = customerService.register("Alice", "Smith", "alice@example.com", "correct-horse-battery");
        Customer b = customerService.register("Bob", "Jones", "bob@example.com", "correct-horse-battery");
        alice = accountService.openAccount(a.getId(), AccountType.CHECKING, "EUR");
        bob = accountService.openAccount(b.getId(), AccountType.CHECKING, "EUR");
        accountService.deposit(alice.getAccountNumber(), new BigDecimal("100.00"), "Initial deposit");
    }

    @Test
    void transferMovesMoneyAndRecordsBothSides() {
        TransferResult result = accountService.transfer(
                alice.getAccountNumber(), bob.getAccountNumber(), new BigDecimal("30.00"), "Rent");

        assertThat(alice.getBalance()).isEqualByComparingTo("70.00");
        assertThat(bob.getBalance()).isEqualByComparingTo("30.00");
        assertThat(result.outgoing().getType()).isEqualTo(TransactionType.TRANSFER_OUT);
        assertThat(result.incoming().getType()).isEqualTo(TransactionType.TRANSFER_IN);
        assertThat(result.incoming().getBalanceAfter()).isEqualByComparingTo("30.00");
    }

    @Test
    void transferWithInsufficientFundsChangesNothing() {
        assertThatThrownBy(() -> accountService.transfer(
                alice.getAccountNumber(), bob.getAccountNumber(), new BigDecimal("500.00"), "Too much"))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(alice.getBalance()).isEqualByComparingTo("100.00");
        assertThat(bob.getBalance()).isEqualByComparingTo("0.00");
        assertThat(bob.getTransactions()).isEmpty();
    }

    @Test
    void transferToSameAccountIsRejected() {
        assertThatThrownBy(() -> accountService.transfer(
                alice.getAccountNumber(), alice.getAccountNumber(), BigDecimal.ONE, "Self"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void transferToUnknownAccountIsRejected() {
        assertThatThrownBy(() -> accountService.transfer(
                alice.getAccountNumber(), "does-not-exist", BigDecimal.ONE, "Nowhere"))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void negativeAmountIsRejected() {
        assertThatThrownBy(() -> accountService.transfer(
                alice.getAccountNumber(), bob.getAccountNumber(), new BigDecimal("-5"), "Sneaky"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
