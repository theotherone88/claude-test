package com.example.springapp.api;

import com.example.springapp.api.dto.RecipientResponse;
import com.example.springapp.api.dto.TransferLimitResponse;
import com.example.springapp.api.dto.TransferRequest;
import com.example.springapp.api.dto.TransferResponse;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final AccountService accountService;
    private final AccessGuard access;

    public TransferController(AccountService accountService, AccessGuard access) {
        this.accountService = accountService;
        this.access = access;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse transfer(@Valid @RequestBody TransferRequest req) {
        // only from your own account; the receiving account may belong to anyone
        access.requireAccount(req.fromAccountNumber());
        return TransferResponse.from(accountService.transfer(
                req.fromAccountNumber(), req.toAccountNumber(), req.amount(), req.description()));
    }

    /** How much more the logged-in customer may send to other customers today, in the given currency. */
    @GetMapping("/limit")
    public TransferLimitResponse limit(@RequestParam @Pattern(regexp = "[A-Z]{3}") String currency) {
        var allowance = accountService.dailyAllowance(access.currentUser().customerId(), currency);
        return new TransferLimitResponse(allowance.currency(), allowance.limit(), allowance.used(), allowance.remaining());
    }

    /**
     * Who the logged-in customer can send money to: the open accounts of all other customers,
     * by owner name. Deliberately only names and account numbers, no email, balance or customer id.
     */
    @GetMapping("/recipients")
    public List<RecipientResponse> recipients() {
        return accountService.getRecipientAccounts(access.currentUser().customerId()).stream()
                .map(RecipientResponse::from).toList();
    }
}
