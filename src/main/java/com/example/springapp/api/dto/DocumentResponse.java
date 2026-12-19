package com.example.springapp.api.dto;

import com.example.springapp.model.CustomerDocument;
import com.example.springapp.model.DocumentCategory;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;

/** A document's details. The file itself is at GET /api/documents/{id}/content. */
public record DocumentResponse(Long id, String title,
                               @Schema(nullable = true) String description,
                               DocumentCategory category,
                               @Schema(nullable = true) LocalDate documentDate,
                               String filename, String contentType, long size,
                               Instant uploadedAt, Instant updatedAt) {

    public static DocumentResponse from(CustomerDocument d) {
        return new DocumentResponse(d.getId(), d.getTitle(), d.getDescription(), d.getCategory(), d.getDocumentDate(),
                d.getFilename(), d.getContentType(), d.getSize(), d.getUploadedAt(), d.getUpdatedAt());
    }
}
