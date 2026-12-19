package com.example.springapp.exception;

import java.math.BigDecimal;

/** A transfer to another customer would take today's total over the daily limit. Maps to 422. */
public class DailyLimitExceededException extends RuntimeException {

    private final BigDecimal limit;
    private final BigDecimal remaining;
    private final String currency;

    public DailyLimitExceededException(BigDecimal limit, BigDecimal remaining, String currency) {
        super("This transfer would exceed your daily limit of %s %s for payments to others. You can still send %s %s today."
                .formatted(limit.toPlainString(), currency, remaining.toPlainString(), currency));
        this.limit = limit;
        this.remaining = remaining;
        this.currency = currency;
    }

    public BigDecimal getLimit() { return limit; }
    public BigDecimal getRemaining() { return remaining; }
    public String getCurrency() { return currency; }
}
