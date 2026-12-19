package com.example.springapp.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailChangeRequest(
        @NotBlank String currentPassword,
        @NotBlank @Email @Size(max = 255) String email) {

    @Override
    public String toString() {
        return "EmailChangeRequest[email=" + email + "]";
    }
}
