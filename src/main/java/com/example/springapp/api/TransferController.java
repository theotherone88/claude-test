package com.example.springapp.api;

import com.example.springapp.api.dto.TransferRequest;
import com.example.springapp.api.dto.TransferResponse;
import com.example.springapp.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final AccountService accountService;

    public TransferController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse transfer(@Valid @RequestBody TransferRequest req) {
        return TransferResponse.from(accountService.transfer(
                req.fromAccountNumber(), req.toAccountNumber(), req.amount(), req.description()));
    }
}
