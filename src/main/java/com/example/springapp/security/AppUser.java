package com.example.springapp.security;

import com.example.springapp.model.Customer;
import com.example.springapp.model.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/**
 * The logged-in user, as kept in the HTTP session. Holds the customer id so ownership
 * checks need no database lookup of the user. Serializable because it lives in the session.
 */
public record AppUser(Long customerId, String email, String passwordHash, Role role)
        implements UserDetails, Serializable {

    public static AppUser of(Customer customer) {
        return new AppUser(customer.getId(), customer.getEmail(), customer.getPasswordHash(), customer.getRole());
    }

    /** The copy kept in the session after login: the hash is only needed while checking the password. */
    public AppUser withoutPassword() {
        return new AppUser(customerId, email, null, role);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    /** Keep the hash out of logs. */
    @Override
    public String toString() {
        return "AppUser[customerId=" + customerId + ", email=" + email + ", role=" + role + "]";
    }
}
