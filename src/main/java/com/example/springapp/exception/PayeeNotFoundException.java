package com.example.springapp.exception;

public class PayeeNotFoundException extends RuntimeException {

    public PayeeNotFoundException(Long id) {
        super("No payee with id " + id);
    }
}
