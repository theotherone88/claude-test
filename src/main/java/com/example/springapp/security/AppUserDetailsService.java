package com.example.springapp.security;

import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.service.CustomerService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Looks up login credentials by email. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final CustomerRepository customers;

    public AppUserDetailsService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return customers.findByEmail(CustomerService.normalizeEmail(email))
                .map(AppUser::of)
                .orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
    }
}
