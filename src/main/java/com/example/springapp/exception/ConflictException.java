package com.example.springapp.exception;

/** The request is valid but clashes with the current state, e.g. a duplicate email. Maps to 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
