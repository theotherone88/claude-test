package com.example.springapp.model;

import java.time.LocalDate;

/**
 * What a customer can say about a document. Strings are already trimmed, with blank optional ones
 * turned into null; see {@link #of}.
 */
public record DocumentMetadata(String title, String description, DocumentCategory category, LocalDate documentDate) {

    public static DocumentMetadata of(String title, String description, DocumentCategory category, LocalDate documentDate) {
        String d = description == null ? null : description.strip();
        return new DocumentMetadata(title.strip(), d == null || d.isEmpty() ? null : d,
                category == null ? DocumentCategory.OTHER : category, documentDate);
    }
}
