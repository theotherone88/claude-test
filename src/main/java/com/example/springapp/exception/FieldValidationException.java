package com.example.springapp.exception;

/**
 * A single field is invalid for a reason only the server can check, e.g. a wrong current password.
 * Answered with 400 and {"errors": {field: message}}, the same shape as Bean Validation failures.
 */
public class FieldValidationException extends RuntimeException {

    private final String field;

    public FieldValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() { return field; }
}
