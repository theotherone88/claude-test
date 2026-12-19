package com.example.springapp.market;

import com.example.springapp.model.MarketIndex;
import com.example.springapp.model.MarketPrice;
import com.example.springapp.model.MarketRegion;
import com.example.springapp.repository.MarketIndexRepository;
import com.example.springapp.repository.MarketPriceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fills empty market tables with the major stock market indices and about a year of made-up daily
 * values, until real prices come from a data provider. The values are a random walk ending near
 * a plausible level: they are <b>not real prices</b>, and the page says so.
 * <p>
 * The same values come out on every start (fixed random seed), ending on the last weekday before today.
 * Runs once: if indices exist it does nothing. Turn it off with {@code bankapp.markets.sample-data=false}
 * (env BANKAPP_MARKET_SAMPLE_DATA=false).
 */
@Component
@ConditionalOnProperty(name = "bankapp.markets.sample-data", havingValue = "true", matchIfMissing = true)
public class MarketDataSeeder implements ApplicationRunner {

    /** Trading days of history per index, about one year. */
    static final int HISTORY_DAYS = 260;

    private static final Logger log = LoggerFactory.getLogger(MarketDataSeeder.class);

    /** symbol, name, country, exchange, region, zone, opens, closes, last value, daily volatility */
    private record Spec(String symbol, String name, String country, String exchange, MarketRegion region,
                        String zone, String opens, String closes, double level, double volatility) {
    }

    private static final List<Spec> INDICES = List.of(
            new Spec("SPX", "S&P 500", "US", "NYSE", MarketRegion.AMERICAS, "America/New_York", "09:30", "16:00", 6850, 0.009),
            new Spec("DJI", "Dow Jones Industrial Average", "US", "NYSE", MarketRegion.AMERICAS, "America/New_York", "09:30", "16:00", 47900, 0.008),
            new Spec("IXIC", "Nasdaq Composite", "US", "Nasdaq", MarketRegion.AMERICAS, "America/New_York", "09:30", "16:00", 23400, 0.012),
            new Spec("DAX", "DAX 40", "DE", "Xetra", MarketRegion.EUROPE, "Europe/Berlin", "09:00", "17:30", 24100, 0.010),
            new Spec("UKX", "FTSE 100", "GB", "London Stock Exchange", MarketRegion.EUROPE, "Europe/London", "08:00", "16:30", 9700, 0.008),
            new Spec("CAC", "CAC 40", "FR", "Euronext Paris", MarketRegion.EUROPE, "Europe/Paris", "09:00", "17:30", 8100, 0.010),
            new Spec("SX5E", "Euro Stoxx 50", "EU", "Eurex", MarketRegion.EUROPE, "Europe/Berlin", "09:00", "17:30", 5700, 0.010),
            new Spec("N225", "Nikkei 225", "JP", "Tokyo Stock Exchange", MarketRegion.ASIA_PACIFIC, "Asia/Tokyo", "09:00", "15:30", 50000, 0.013),
            new Spec("HSI", "Hang Seng", "HK", "Hong Kong Exchange", MarketRegion.ASIA_PACIFIC, "Asia/Hong_Kong", "09:30", "16:00", 25800, 0.014),
            new Spec("AS51", "S&P/ASX 200", "AU", "ASX", MarketRegion.ASIA_PACIFIC, "Australia/Sydney", "10:00", "16:00", 8600, 0.008));

    private final MarketIndexRepository indices;
    private final MarketPriceRepository prices;

    public MarketDataSeeder(MarketIndexRepository indices, MarketPriceRepository prices) {
        this.indices = indices;
        this.prices = prices;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (indices.count() > 0) {
            return;
        }
        List<LocalDate> days = tradingDays(LocalDate.now(ZoneOffset.UTC), HISTORY_DAYS);
        Random random = new Random(7);
        for (int i = 0; i < INDICES.size(); i++) {
            Spec s = INDICES.get(i);
            MarketIndex index = indices.save(new MarketIndex(s.symbol(), s.name(), s.country(), s.exchange(), s.region(),
                    s.zone(), LocalTime.parse(s.opens()), LocalTime.parse(s.closes()), i));
            prices.saveAll(walk(index, days, s.level(), s.volatility(), random));
        }
        log.info("Sample market data loaded: {} indices, {} trading days each, up to {} (not real prices)",
                INDICES.size(), days.size(), days.getLast());
    }

    /** The {@code count} weekdays before {@code today}, oldest first. */
    static List<LocalDate> tradingDays(LocalDate today, int count) {
        List<LocalDate> days = new ArrayList<>(count);
        LocalDate d = today.minusDays(1);
        while (days.size() < count) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                days.addFirst(d);
            }
            d = d.minusDays(1);
        }
        return days;
    }

    /**
     * Walks backwards from {@code last}: each earlier close is the later one undone by a random daily
     * move, with a slight upward drift over the year, as stock markets mostly have.
     */
    private static List<MarketPrice> walk(MarketIndex index, List<LocalDate> days, double last, double volatility,
                                          Random random) {
        double[] closes = new double[days.size()];
        closes[closes.length - 1] = last;
        for (int i = closes.length - 1; i > 0; i--) {
            double move = 0.0003 + volatility * random.nextGaussian();
            closes[i - 1] = closes[i] / (1 + move);
        }
        List<MarketPrice> result = new ArrayList<>(days.size());
        for (int i = 0; i < days.size(); i++) {
            result.add(new MarketPrice(index, days.get(i), BigDecimal.valueOf(closes[i]).setScale(2, RoundingMode.HALF_UP)));
        }
        return result;
    }
}
