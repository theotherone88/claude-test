package com.example.springapp.api;

import com.example.springapp.api.dto.AccountResponse;
import com.example.springapp.api.dto.CustomerRequest;
import com.example.springapp.api.dto.CustomerResponse;
import com.example.springapp.api.dto.OpenAccountRequest;
import com.example.springapp.api.dto.PageResponse;
import com.example.springapp.model.Account;
import com.example.springapp.model.Customer;
import com.example.springapp.service.AccountService;
import com.example.springapp.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final AccountService accountService;

    public CustomerController(CustomerService customerService, AccountService accountService) {
        this.customerService = customerService;
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest req) {
        Customer customer = customerService.register(req.firstName(), req.lastName(), req.email());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(customer.getId()).toUri();
        return ResponseEntity.created(location).body(CustomerResponse.from(customer));
    }

    @GetMapping
    public PageResponse<CustomerResponse> list(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC)
                                               Pageable pageable) {
        return PageResponse.from(customerService.listCustomers(pageable), CustomerResponse::from);
    }

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable Long id) {
        return CustomerResponse.from(customerService.getCustomer(id));
    }

    @PutMapping("/{id}")
    public CustomerResponse update(@PathVariable Long id, @Valid @RequestBody CustomerRequest req) {
        return CustomerResponse.from(customerService.update(id, req.firstName(), req.lastName(), req.email()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---- a customer's accounts ----

    @GetMapping("/{id}/accounts")
    public List<AccountResponse> accounts(@PathVariable Long id) {
        return accountService.getAccountsOf(id).stream().map(AccountResponse::from).toList();
    }

    @PostMapping("/{id}/accounts")
    public ResponseEntity<AccountResponse> openAccount(@PathVariable Long id,
                                                       @Valid @RequestBody OpenAccountRequest req) {
        Account account = accountService.openAccount(id, req.type(), req.currency());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/accounts/{number}").buildAndExpand(account.getAccountNumber()).toUri();
        return ResponseEntity.created(location).body(AccountResponse.from(account));
    }
}
