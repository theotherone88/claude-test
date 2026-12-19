package com.example.springapp.api;

import com.example.springapp.api.dto.PayeeRequest;
import com.example.springapp.api.dto.PayeeResponse;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.PayeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The logged-in customer's saved payees. Always the caller's own: there is no customer id in the path. */
@RestController
@RequestMapping("/api/payees")
public class PayeeController {

    private final PayeeService payeeService;
    private final AccessGuard access;

    public PayeeController(PayeeService payeeService, AccessGuard access) {
        this.payeeService = payeeService;
        this.access = access;
    }

    @GetMapping
    public List<PayeeResponse> list() {
        return payeeService.list(access.currentUser().customerId()).stream().map(PayeeResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PayeeResponse add(@Valid @RequestBody PayeeRequest req) {
        return PayeeResponse.from(payeeService.add(access.currentUser().customerId(), req.accountNumber(), req.nickname()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        payeeService.delete(access.currentUser().customerId(), id);
        return ResponseEntity.noContent().build();
    }
}
