package com.example.springapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * A stock market index, such as the DAX, and the hours its exchange trades. Its values are in points,
 * not money. The daily values themselves are {@link MarketPrice}s.
 */
@Entity
@Table(name = "market_indices")
public class MarketIndex {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short code used in URLs, e.g. "DAX" or "SPX". */
    @Column(nullable = false, unique = true, length = 16)
    private String symbol;

    @Column(nullable = false, length = 100)
    private String name;

    /** ISO 3166 country code, or "EU" for indices across the euro area. */
    @Column(nullable = false, length = 2)
    private String country;

    @Column(nullable = false, length = 60)
    private String exchange;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MarketRegion region;

    /** The exchange's time zone, in which {@link #opensAt} and {@link #closesAt} are meant. */
    @Column(nullable = false, length = 40)
    private String timeZone;

    @Column(nullable = false)
    private LocalTime opensAt;

    @Column(nullable = false)
    private LocalTime closesAt;

    /** Position on the page, regions in order: Americas, Europe, Asia-Pacific. */
    @Column(nullable = false)
    private int sortOrder;

    protected MarketIndex() {
        // required by JPA
    }

    public MarketIndex(String symbol, String name, String country, String exchange, MarketRegion region,
                       String timeZone, LocalTime opensAt, LocalTime closesAt, int sortOrder) {
        this.symbol = symbol;
        this.name = name;
        this.country = country;
        this.exchange = exchange;
        this.region = region;
        this.timeZone = ZoneId.of(timeZone).getId(); // fails fast on a misspelt zone
        this.opensAt = opensAt;
        this.closesAt = closesAt;
        this.sortOrder = sortOrder;
    }

    /**
     * Whether the exchange is in its trading hours at {@code now}: a weekday between opening and closing
     * time, local to the exchange. Public holidays and lunch breaks are not taken into account.
     */
    public boolean isOpenAt(Instant now) {
        ZonedDateTime local = now.atZone(ZoneId.of(timeZone));
        DayOfWeek day = local.getDayOfWeek();
        LocalTime time = local.toLocalTime();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY
                && !time.isBefore(opensAt) && time.isBefore(closesAt);
    }

    public Long getId() { return id; }
    public String getSymbol() { return symbol; }
    public String getName() { return name; }
    public String getCountry() { return country; }
    public String getExchange() { return exchange; }
    public MarketRegion getRegion() { return region; }
    public String getTimeZone() { return timeZone; }
    public LocalTime getOpensAt() { return opensAt; }
    public LocalTime getClosesAt() { return closesAt; }
    public int getSortOrder() { return sortOrder; }
}
