package com.example.springapp.repository;

import com.example.springapp.model.MarketIndex;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MarketIndexRepository extends JpaRepository<MarketIndex, Long> {

    List<MarketIndex> findAllByOrderBySortOrderAsc();

    Optional<MarketIndex> findBySymbolIgnoreCase(String symbol);
}
