package com.example.springapp.api;

import com.example.springapp.api.dto.MarketHistory;
import com.example.springapp.api.dto.MarketSummary;
import com.example.springapp.service.MarketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * The major stock market indices, for any logged-in customer. Currently sample data, not real prices.
 */
@RestController
@RequestMapping("/api/markets")
public class MarketController {

    private final MarketService markets;

    public MarketController(MarketService markets) {
        this.markets = markets;
    }

    @Operation(summary = "All indices with their latest close and change",
            description = "Grouped by region (Americas, Europe, Asia-Pacific). Sample data, not real prices.")
    @GetMapping
    public List<MarketSummary> overview() {
        return markets.overview(Instant.now());
    }

    @Operation(summary = "An index's daily closes over a range")
    @GetMapping("/{symbol}")
    public MarketHistory history(@PathVariable String symbol,
                                 @Parameter(description = "1M, 3M, 6M or 1Y") @RequestParam(defaultValue = "3M") String range) {
        return markets.history(symbol, range);
    }
}
