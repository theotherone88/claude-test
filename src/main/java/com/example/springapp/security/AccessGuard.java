package com.example.springapp.security;

import com.example.springapp.exception.AccountNotFoundException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.repository.AccountRepository;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Ownership checks. A customer asking for someone else's data gets the same 404 as for data
 * that does not exist, so customer ids and account numbers cannot be probed. Admins pass every check.
 */
@Component
public class AccessGuard {

    private final AccountRepository accounts;

    public AccessGuard(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public AppUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AppUser user)) {
            throw new AuthenticationCredentialsNotFoundException("Not logged in");
        }
        return user;
    }

    public void requireCustomer(Long customerId) {
        if (isAdmin()) return;
        if (!Objects.equals(currentUser().customerId(), customerId)) {
            throw new CustomerNotFoundException(customerId);
        }
    }

    public void requireAccount(String accountNumber) {
        if (isAdmin()) return;
        Long owner = accounts.findOwnerIdByAccountNumber(accountNumber).orElse(null);
        if (!Objects.equals(owner, currentUser().customerId())) {
            throw new AccountNotFoundException(accountNumber);
        }
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
