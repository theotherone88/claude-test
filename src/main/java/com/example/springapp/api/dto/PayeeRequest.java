package com.example.springapp.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PayeeRequest(
        @NotBlank @Size(max = 34) String accountNumber,
        @NotBlank @Size(max = 100) String nickname) {
}
