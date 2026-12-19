package com.example.springapp.exception;

public class MarketIndexNotFoundException extends RuntimeException {

    public MarketIndexNotFoundException(String symbol) {
        super("No market index " + symbol);
    }
}
