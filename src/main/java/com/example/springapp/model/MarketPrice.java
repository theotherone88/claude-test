package com.example.springapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;

/** An index's closing value on one trading day, in points. */
@Entity
@Table(name = "market_prices",
        uniqueConstraints = @UniqueConstraint(columnNames = {"index_id", "trading_date"}),
        indexes = @Index(columnList = "index_id, trading_date"))
public class MarketPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "index_id", nullable = false, updatable = false)
    private MarketIndex index;

    @Column(name = "trading_date", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "close_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal close;

    protected MarketPrice() {
        // required by JPA
    }

    public MarketPrice(MarketIndex index, LocalDate date, BigDecimal close) {
        this.index = index;
        this.date = date;
        this.close = close;
    }

    public Long getId() { return id; }
    public MarketIndex getIndex() { return index; }
    public LocalDate getDate() { return date; }
    public BigDecimal getClose() { return close; }
}
