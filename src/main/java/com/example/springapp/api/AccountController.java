package com.example.springapp.api;

import com.example.springapp.api.dto.AccountResponse;
import com.example.springapp.api.dto.MoneyRequest;
import com.example.springapp.api.dto.PageResponse;
import com.example.springapp.api.dto.TransactionResponse;
import com.example.springapp.pdf.StatementPdfRenderer;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.AccountService;
import com.example.springapp.service.StatementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
    private final StatementService statementService;
    private final StatementPdfRenderer statementPdf;
    private final AccessGuard access;

    public AccountController(AccountService accountService, StatementService statementService,
                             StatementPdfRenderer statementPdf, AccessGuard access) {
        this.accountService = accountService;
        this.statementService = statementService;
        this.statementPdf = statementPdf;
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

    @Operation(summary = "Download a PDF of selected transactions of this account",
            description = "Lists only the given transactions, newest first, with money in, money out and net. "
                    + "At most " + StatementService.MAX_SELECTED + " ids.")
    @ApiResponse(responseCode = "200", description = "The statement",
            content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE,
                    schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "No ids, too many, or an id that is not in this account",
            content = @Content)
    @GetMapping(value = "/statement", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> selectionStatement(
            @PathVariable String accountNumber,
            @Parameter(description = "Ids of the transactions to include", example = "12,15,18")
            @RequestParam List<Long> ids) {
        access.requireAccount(accountNumber);
        byte[] pdf = statementPdf.render(statementService.buildSelection(accountNumber, ids));
        String filename = "selected-transactions-%s.pdf".formatted(accountNumber);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(filename).build().toString())
                .body(pdf);
    }

    /**
     * Newest first by default. {@code sort} accepts createdAt, amount and balanceAfter, each ,asc or ,desc;
     * amount is always positive, so it sorts by size whichever way the money went.
     */
    @GetMapping("/transactions")
    public PageResponse<TransactionResponse> statement(
            @PathVariable String accountNumber,
            @Parameter(description = "Only entries whose description contains this text (case ignored)")
            @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        access.requireAccount(accountNumber);
        return PageResponse.from(accountService.getStatement(accountNumber, q, pageable), TransactionResponse::from);
    }
}
