package com.example.springapp.service;

import com.example.springapp.api.dto.MarketHistory;
import com.example.springapp.api.dto.MarketSummary;
import com.example.springapp.exception.FieldValidationException;
import com.example.springapp.exception.MarketIndexNotFoundException;
import com.example.springapp.model.MarketIndex;
import com.example.springapp.model.MarketPrice;
import com.example.springapp.repository.MarketIndexRepository;
import com.example.springapp.repository.MarketPriceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Stock market indices and their daily closes, read from the database. For now that holds sample data
 * (see MarketDataSeeder); a data provider can fill the same tables later without changing this API.
 */
@Service
@Transactional(readOnly = true)
public class MarketService {

    /** The ranges the history can be asked for, in months. */
    public static final Map<String, Integer> RANGES = Map.of("1M", 1, "3M", 3, "6M", 6, "1Y", 12);

    private final MarketIndexRepository indices;
    private final MarketPriceRepository prices;

    public MarketService(MarketIndexRepository indices, MarketPriceRepository prices) {
        this.indices = indices;
        this.prices = prices;
    }

    /** Every index with its latest close, by region; indices without any close yet are left out. */
    public List<MarketSummary> overview(Instant now) {
        return indices.findAllByOrderBySortOrderAsc().stream()
                .map(index -> summary(index, now))
                .filter(s -> s != null)
                .toList();
    }

    public MarketHistory history(String symbol, String range) {
        Integer months = range == null ? null : RANGES.get(range.toUpperCase());
        if (months == null) {
            throw new FieldValidationException("range", "must be one of 1M, 3M, 6M, 1Y");
        }
        MarketIndex index = indices.findBySymbolIgnoreCase(symbol).orElseThrow(() -> new MarketIndexNotFoundException(symbol));
        List<MarketPrice> latest = prices.findTop31ByIndexIdOrderByDateDesc(index.getId());
        if (latest.isEmpty()) {
            return new MarketHistory(index.getSymbol(), index.getName(), range.toUpperCase(), List.of(), null, null, null, null);
        }
        LocalDate from = latest.getFirst().getDate().minusMonths(months);
        List<MarketPrice> window = prices.findByIndexIdAndDateGreaterThanEqualOrderByDateAsc(index.getId(), from);
        BigDecimal first = window.getFirst().getClose();
        BigDecimal last = window.getLast().getClose();
        return new MarketHistory(index.getSymbol(), index.getName(), range.toUpperCase(),
                window.stream().map(p -> new MarketHistory.Point(p.getDate(), p.getClose())).toList(),
                last.subtract(first), percent(last.subtract(first), first),
                window.stream().map(MarketPrice::getClose).max(BigDecimal::compareTo).orElseThrow(),
                window.stream().map(MarketPrice::getClose).min(BigDecimal::compareTo).orElseThrow());
    }

    private MarketSummary summary(MarketIndex index, Instant now) {
        List<MarketPrice> latest = prices.findTop31ByIndexIdOrderByDateDesc(index.getId()); // newest first
        if (latest.isEmpty()) {
            return null;
        }
        MarketPrice last = latest.getFirst();
        BigDecimal previous = latest.size() > 1 ? latest.get(1).getClose() : last.getClose();
        BigDecimal change = last.getClose().subtract(previous);
        LocalDate yearAgo = last.getDate().minusWeeks(52);
        return new MarketSummary(index.getSymbol(), index.getName(), index.getCountry(), index.getExchange(),
                index.getRegion(), index.getTimeZone(), index.getOpensAt().toString(), index.getClosesAt().toString(),
                index.isOpenAt(now), last.getDate(), last.getClose(), previous, change, percent(change, previous),
                prices.highSince(index.getId(), yearAgo), prices.lowSince(index.getId(), yearAgo),
                latest.stream().limit(30).map(MarketPrice::getClose).toList().reversed());
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP);
    }
}
