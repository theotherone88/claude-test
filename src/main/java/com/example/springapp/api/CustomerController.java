package com.example.springapp.api;

import com.example.springapp.api.dto.AccountResponse;
import com.example.springapp.api.dto.CustomerRequest;
import com.example.springapp.api.dto.CustomerResponse;
import com.example.springapp.api.dto.OpenAccountRequest;
import com.example.springapp.api.dto.PageResponse;
import com.example.springapp.model.Account;
import com.example.springapp.model.Customer;
import com.example.springapp.pdf.StatementPdfRenderer;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.AccountService;
import com.example.springapp.service.CustomerService;
import com.example.springapp.service.CustomerStatement;
import com.example.springapp.service.StatementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Customers see and change only themselves; listing and deleting customers is for admins.
 * Sign-up is POST /api/auth/register.
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final AccountService accountService;
    private final StatementService statementService;
    private final StatementPdfRenderer statementPdf;
    private final AccessGuard access;

    public CustomerController(CustomerService customerService, AccountService accountService,
                              StatementService statementService, StatementPdfRenderer statementPdf,
                              AccessGuard access) {
        this.customerService = customerService;
        this.accountService = accountService;
        this.statementService = statementService;
        this.statementPdf = statementPdf;
        this.access = access;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public PageResponse<CustomerResponse> list(@ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC)
                                               Pageable pageable) {
        return PageResponse.from(customerService.listCustomers(pageable), CustomerResponse::from);
    }

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable Long id) {
        access.requireCustomer(id);
        return CustomerResponse.from(customerService.getCustomer(id));
    }

    @PutMapping("/{id}")
    public CustomerResponse update(@PathVariable Long id, @Valid @RequestBody CustomerRequest req) {
        access.requireCustomer(id);
        return CustomerResponse.from(customerService.update(id, req.firstName(), req.lastName(), req.email(), req.profile()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---- a customer's accounts ----

    @GetMapping("/{id}/accounts")
    public List<AccountResponse> accounts(@PathVariable Long id) {
        access.requireCustomer(id);
        return accountService.getAccountsOf(id).stream().map(AccountResponse::from).toList();
    }

    @PostMapping("/{id}/accounts")
    public ResponseEntity<AccountResponse> openAccount(@PathVariable Long id,
                                                       @Valid @RequestBody OpenAccountRequest req) {
        access.requireCustomer(id);
        Account account = accountService.openAccount(id, req.type(), req.currency());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/accounts/{number}").buildAndExpand(account.getAccountNumber()).toUri();
        return ResponseEntity.created(location).body(AccountResponse.from(account));
    }

    // ---- printable statement ----

    @Operation(summary = "Download a PDF statement of all the customer's transactions",
            description = """
                    One section per account with opening balance, every transaction and closing balance,
                    plus a summary of money in and out. Without dates the statement runs from the day the
                    customer registered until today. Dates are inclusive and use the statement time zone.""")
    @ApiResponse(responseCode = "200", description = "The statement",
            content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE,
                    schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "'from' is after 'to'", content = @Content)
    @ApiResponse(responseCode = "404", description = "Customer not found", content = @Content)
    @GetMapping(value = "/{id}/statement", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> statement(
            @PathVariable Long id,
            @Parameter(description = "First day to include (yyyy-MM-dd)", example = "2026-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Last day to include (yyyy-MM-dd)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        access.requireCustomer(id);
        CustomerStatement statement = statementService.build(id, from, to);
        byte[] pdf = statementPdf.render(statement);
        String filename = "statement-%d-%s-to-%s.pdf".formatted(id, statement.from(), statement.to());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                // inline: browsers and Swagger UI show it; "Save as" still uses the file name
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(filename).build().toString())
                .body(pdf);
    }
}
