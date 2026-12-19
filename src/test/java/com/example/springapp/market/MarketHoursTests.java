package com.example.springapp.market;

import com.example.springapp.model.MarketIndex;
import com.example.springapp.model.MarketRegion;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Exchange hours and the trading days the sample data is generated for. */
class MarketHoursTests {

    private final MarketIndex dax = new MarketIndex("DAX", "DAX 40", "DE", "Xetra", MarketRegion.EUROPE,
            "Europe/Berlin", LocalTime.of(9, 0), LocalTime.of(17, 30), 0);

    @Test
    void openOnlyOnWeekdaysWithinLocalHours() {
        // Wednesday 2 December 2026; Berlin is UTC+1 in winter
        assertThat(dax.isOpenAt(Instant.parse("2026-12-02T07:59:00Z"))).isFalse(); // 08:59 Berlin
        assertThat(dax.isOpenAt(Instant.parse("2026-12-02T08:00:00Z"))).isTrue();  // 09:00
        assertThat(dax.isOpenAt(Instant.parse("2026-12-02T16:29:00Z"))).isTrue();  // 17:29
        assertThat(dax.isOpenAt(Instant.parse("2026-12-02T16:30:00Z"))).isFalse(); // 17:30, closed
        assertThat(dax.isOpenAt(Instant.parse("2026-12-05T10:00:00Z"))).isFalse(); // Saturday
        // summer time: 09:00 Berlin is 07:00 UTC
        assertThat(dax.isOpenAt(Instant.parse("2026-07-01T07:00:00Z"))).isTrue();
    }

    @Test
    void tradingDaysAreWeekdaysBeforeToday() {
        List<LocalDate> days = MarketDataSeeder.tradingDays(LocalDate.of(2026, 12, 7), 10); // a Monday
        assertThat(days).hasSize(10).isSorted();
        assertThat(days.getLast()).isEqualTo(LocalDate.of(2026, 12, 4)); // the Friday before
        assertThat(days).allMatch(d -> d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY);
    }
}
