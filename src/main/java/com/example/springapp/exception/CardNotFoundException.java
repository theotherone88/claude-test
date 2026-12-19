package com.example.springapp.exception;

public class CardNotFoundException extends RuntimeException {

    public CardNotFoundException(Long id) {
        super("No card with id " + id);
    }
}
