package com.example.springapp.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 72 is BCrypt's input limit, as at registration. */
public record PasswordChangeRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 12, max = 72) String newPassword) {

    @Override
    public String toString() {
        return "PasswordChangeRequest[***]";
    }
}
