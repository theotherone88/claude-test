package com.example.springapp.service;

import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.TransactionType;
import com.example.springapp.service.CustomerStatement.AccountSection;
import com.example.springapp.service.CustomerStatement.Line;
import com.example.springapp.service.CustomerStatement.Slice;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerStatementTests {

    @Test
    void outgoingsAreGroupedByDescriptionLargestFirst() {
        AccountSection a = section(
                out("Groceries", "20.00"),
                in("Salary", "999.00"),
                out(" groceries", "30.00"),
                out("Rent", "400.00"),
                out(null, "5.00"),
                transferOut("", "7.00"));

        assertThat(a.outgoings(6)).containsExactly(
                slice("Rent", "400.00"),
                slice("Groceries", "50.00"),
                slice("Transfer out", "7.00"),
                slice("Withdrawal", "5.00"));
    }

    @Test
    void smallestOutgoingsAreFoldedIntoOther() {
        AccountSection a = section(
                out("A", "60.00"), out("B", "50.00"), out("C", "40.00"),
                out("D", "30.00"), out("E", "20.00"), out("F", "10.00"));

        assertThat(a.outgoings(4)).containsExactly(
                slice("A", "60.00"), slice("B", "50.00"), slice("C", "40.00"),
                slice(CustomerStatement.OTHER, "60.00"));
        assertThat(a.outgoings(6)).hasSize(6);
    }

    @Test
    void noOutgoingsMeansNoSlices() {
        assertThat(section(in("Salary", "10.00")).outgoings(6)).isEmpty();
    }

    private static Slice slice(String label, String amount) {
        return new Slice(label, new BigDecimal(amount));
    }

    private static AccountSection section(Line... lines) {
        return new AccountSection("1234567890", AccountType.CHECKING, "EUR", AccountStatus.OPEN,
                BigDecimal.ZERO, BigDecimal.ZERO, List.of(lines));
    }

    private static Line out(String description, String amount) {
        return line(TransactionType.WITHDRAWAL, description, amount);
    }

    private static Line transferOut(String description, String amount) {
        return line(TransactionType.TRANSFER_OUT, description, amount);
    }

    private static Line in(String description, String amount) {
        return line(TransactionType.DEPOSIT, description, amount);
    }

    private static Line line(TransactionType type, String description, String amount) {
        return new Line(Instant.EPOCH, type, description, new BigDecimal(amount), BigDecimal.ZERO);
    }
}
