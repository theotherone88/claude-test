package com.example.springapp.api;

import com.example.springapp.exception.AccountClosedException;
import com.example.springapp.exception.AccountNotFoundException;
import com.example.springapp.exception.CardNotFoundException;
import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.exception.DailyLimitExceededException;
import com.example.springapp.exception.DocumentNotFoundException;
import com.example.springapp.exception.FieldValidationException;
import com.example.springapp.exception.InsufficientFundsException;
import com.example.springapp.exception.MarketIndexNotFoundException;
import com.example.springapp.exception.PayeeNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Turns exceptions into RFC 9457 problem responses (application/problem+json).
 * Extending ResponseEntityExceptionHandler also covers Spring's own errors,
 * such as malformed JSON or an unsupported HTTP method, in the same format.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({CustomerNotFoundException.class, AccountNotFoundException.class, PayeeNotFoundException.class,
            DocumentNotFoundException.class, CardNotFoundException.class, MarketIndexNotFoundException.class})
    ProblemDetail notFound(RuntimeException ex) {
        return problem(HttpStatus.NOT_FOUND, "Not found", ex.getMessage());
    }

    /** Same answer for an unknown email and a wrong password, so logins cannot test which emails exist. */
    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials(BadCredentialsException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "Login failed", "Invalid email or password.");
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ProblemDetail insufficientFunds(InsufficientFundsException ex) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient funds", ex.getMessage());
    }

    @ExceptionHandler(DailyLimitExceededException.class)
    ProblemDetail dailyLimit(DailyLimitExceededException ex) {
        ProblemDetail body = problem(HttpStatus.UNPROCESSABLE_ENTITY, "Daily limit reached", ex.getMessage());
        body.setProperty("limit", ex.getLimit());
        body.setProperty("remaining", ex.getRemaining());
        body.setProperty("currency", ex.getCurrency());
        return body;
    }

    @ExceptionHandler({ConflictException.class, AccountClosedException.class})
    ProblemDetail conflict(RuntimeException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concurrentUpdate(OptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, "Concurrent update",
                "The account was changed by another request. Please retry.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrity(DataIntegrityViolationException ex) {
        // e.g. two requests registering the same email at the same moment
        return problem(HttpStatus.CONFLICT, "Conflict", "The request clashes with existing data.");
    }

    @ExceptionHandler(FieldValidationException.class)
    ProblemDetail fieldInvalid(FieldValidationException ex) {
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Validation failed", "One or more fields are invalid.");
        body.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return body;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Bad request", ex.getMessage());
    }

    /** Validation failures list every invalid field, e.g. {"errors": {"amount": "must be greater than 0"}}. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Validation failed", "One or more fields are invalid.");
        body.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(body);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        return pd;
    }
}
