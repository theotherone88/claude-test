package com.example.springapp.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** An index's daily closes over a range, with the change over that range. */
public record MarketHistory(
        String symbol, String name,
        @Schema(allowableValues = {"1M", "3M", "6M", "1Y"}) String range,
        @Schema(description = "Oldest first") List<Point> points,
        @Schema(description = "Last close minus first close of the range") BigDecimal change,
        @Schema(description = "change in percent of the first close, 2 decimals") BigDecimal changePercent,
        BigDecimal high,
        BigDecimal low) {

    public record Point(LocalDate date, BigDecimal close) {
    }
}
