package com.example.springapp.exception;

public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(String accountNumber) {
        super("No account with number " + accountNumber);
    }
}
