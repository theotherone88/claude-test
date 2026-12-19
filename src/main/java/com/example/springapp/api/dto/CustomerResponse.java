package com.example.springapp.api.dto;

import com.example.springapp.model.Customer;
import com.example.springapp.model.Role;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** Address and occupation are null until the customer fills them in. */
public record CustomerResponse(Long id, String firstName, String lastName, String email, Role role, Instant createdAt,
                               @Schema(nullable = true) String street,
                               @Schema(nullable = true) String postalCode,
                               @Schema(nullable = true) String city,
                               @Schema(nullable = true) String country,
                               @Schema(nullable = true) String occupation) {

    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getRole(),
                c.getCreatedAt(), c.getStreet(), c.getPostalCode(), c.getCity(), c.getCountry(), c.getOccupation());
    }
}
