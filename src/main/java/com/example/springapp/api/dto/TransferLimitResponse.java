package com.example.springapp.api.dto;

import java.math.BigDecimal;

/** How much more the customer may send to other customers today, in one currency. */
public record TransferLimitResponse(String currency, BigDecimal dailyLimit, BigDecimal usedToday, BigDecimal remainingToday) {
}
