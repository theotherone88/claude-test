package com.example.springapp.api;

import com.example.springapp.api.dto.AccountResponse;
import com.example.springapp.api.dto.MoneyRequest;
import com.example.springapp.api.dto.PageResponse;
import com.example.springapp.api.dto.TransactionResponse;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.AccountService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Accounts are opened under a customer (POST /api/customers/{id}/accounts).
 * There is no update: balances only change through deposits, withdrawals and transfers.
 * DELETE closes the account instead of removing it, so its history is kept.
 * Every endpoint is limited to the account's owner (and admins).
 */
@RestController
@RequestMapping("/api/accounts/{accountNumber}")
public class AccountController {

    private final AccountService accountService;
    private final AccessGuard access;

    public AccountController(AccountService accountService, AccessGuard access) {
        this.accountService = accountService;
        this.access = access;
    }

    @GetMapping
    public AccountResponse get(@PathVariable String accountNumber) {
        access.requireAccount(accountNumber);
        return AccountResponse.from(accountService.getAccount(accountNumber));
    }

    @DeleteMapping
    public AccountResponse close(@PathVariable String accountNumber) {
        access.requireAccount(accountNumber);
        return AccountResponse.from(accountService.closeAccount(accountNumber));
    }

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse deposit(@PathVariable String accountNumber, @Valid @RequestBody MoneyRequest req) {
        access.requireAccount(accountNumber);
        return TransactionResponse.from(accountService.deposit(accountNumber, req.amount(), req.description()));
    }

    @PostMapping("/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse withdraw(@PathVariable String accountNumber, @Valid @RequestBody MoneyRequest req) {
        access.requireAccount(accountNumber);
        return TransactionResponse.from(accountService.withdraw(accountNumber, req.amount(), req.description()));
    }

    @GetMapping("/transactions")
    public PageResponse<TransactionResponse> statement(@PathVariable String accountNumber,
                                                       @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        access.requireAccount(accountNumber);
        return PageResponse.from(accountService.getStatement(accountNumber, pageable), TransactionResponse::from);
    }
}
