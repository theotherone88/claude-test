package com.example.springapp.api.dto;

import com.example.springapp.model.DocumentCategory;
import com.example.springapp.model.DocumentMetadata;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Changing a document's details (PUT): leaving out the description or date clears it. */
public record DocumentMetadataRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @NotNull DocumentCategory category,
        @PastOrPresent LocalDate documentDate) {

    public DocumentMetadata metadata() {
        return DocumentMetadata.of(title, description, category, documentDate);
    }
}
