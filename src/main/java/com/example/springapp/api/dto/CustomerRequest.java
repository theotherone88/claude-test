package com.example.springapp.api.dto;

import com.example.springapp.model.CustomerProfile;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body for updating (PUT) a customer's details. Passwords are set at registration.
 * Address and occupation are optional; as with any PUT, leaving one out clears it.
 */
public record CustomerRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 200) String street,
        @Size(max = 20) String postalCode,
        @Size(max = 100) String city,
        @Size(max = 100) String country,
        @Size(max = 100) String occupation) {

    public CustomerProfile profile() {
        return new CustomerProfile(street, postalCode, city, country, occupation);
    }
}
