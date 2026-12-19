package com.example.springapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/**
 * The bytes of an uploaded document, in their own table so that listing documents never loads
 * the files themselves.
 */
@Entity
@Table(name = "document_files")
public class DocumentFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Lob
    @Column(nullable = false, updatable = false)
    private byte[] bytes;

    protected DocumentFile() {
        // required by JPA
    }

    DocumentFile(byte[] bytes) {
        this.bytes = bytes;
    }

    public byte[] getBytes() { return bytes; }
}
