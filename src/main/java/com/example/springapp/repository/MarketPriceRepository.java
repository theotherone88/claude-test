package com.example.springapp.repository;

import com.example.springapp.model.MarketPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface MarketPriceRepository extends JpaRepository<MarketPrice, Long> {

    /** The most recent closes first; use with a page size for "the last n". */
    List<MarketPrice> findTop31ByIndexIdOrderByDateDesc(Long indexId);

    List<MarketPrice> findByIndexIdAndDateGreaterThanEqualOrderByDateAsc(Long indexId, LocalDate from);

    @Query("select max(p.close) from MarketPrice p where p.index.id = :indexId and p.date >= :from")
    BigDecimal highSince(Long indexId, LocalDate from);

    @Query("select min(p.close) from MarketPrice p where p.index.id = :indexId and p.date >= :from")
    BigDecimal lowSince(Long indexId, LocalDate from);
}
