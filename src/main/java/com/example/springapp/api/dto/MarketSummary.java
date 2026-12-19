package com.example.springapp.api.dto;

import com.example.springapp.model.MarketRegion;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** One index on the markets overview: its latest close, the day's change and a small trend line. */
public record MarketSummary(
        String symbol, String name, String country, String exchange, MarketRegion region,
        @Schema(description = "IANA time zone of the exchange, e.g. Europe/Berlin") String timeZone,
        @Schema(description = "Opening time, local to the exchange (HH:mm)") String opensAt,
        @Schema(description = "Closing time, local to the exchange (HH:mm)") String closesAt,
        @Schema(description = "Whether the exchange is in its trading hours now (public holidays not counted)") boolean open,
        @Schema(description = "Trading day of the latest close") LocalDate asOf,
        @Schema(description = "Latest close, in points") BigDecimal value,
        BigDecimal previousClose,
        @Schema(description = "value - previousClose") BigDecimal change,
        @Schema(description = "change in percent of previousClose, 2 decimals") BigDecimal changePercent,
        BigDecimal high52Weeks,
        BigDecimal low52Weeks,
        @Schema(description = "The last 30 closes, oldest first, for a small trend line") List<BigDecimal> recent) {
}
