package com.example.springapp.api.dto;

import com.example.springapp.model.Customer;
import com.example.springapp.model.Role;

import java.time.Instant;

public record CustomerResponse(Long id, String firstName, String lastName, String email, Role role, Instant createdAt) {

    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getRole(),
                c.getCreatedAt());
    }
}
