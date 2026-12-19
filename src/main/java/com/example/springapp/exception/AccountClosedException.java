package com.example.springapp.exception;

public class AccountClosedException extends RuntimeException {

    public AccountClosedException(String accountNumber) {
        super("Account " + accountNumber + " is closed");
    }
}
