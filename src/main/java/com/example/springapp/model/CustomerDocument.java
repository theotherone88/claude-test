package com.example.springapp.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A file a customer uploaded, with the details they gave it. The file's type is what its bytes
 * show it to be, never what the browser claimed.
 */
@Entity
@Table(name = "documents")
public class CustomerDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, updatable = false)
    private Customer owner;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentCategory category;

    /** The date printed on the document (e.g. of a payslip), if the customer gives one. */
    private LocalDate documentDate;

    /** The name of the file as uploaded, without any folder. */
    @Column(nullable = false, length = 255, updatable = false)
    private String filename;

    @Column(nullable = false, length = 50, updatable = false)
    private String contentType;

    @Column(nullable = false, updatable = false)
    private long size;

    @OneToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "file_id", nullable = false, updatable = false)
    private DocumentFile file;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected CustomerDocument() {
        // required by JPA
    }

    public CustomerDocument(Customer owner, String filename, String contentType, byte[] bytes, DocumentMetadata metadata) {
        this.owner = owner;
        this.filename = filename;
        this.contentType = contentType;
        this.size = bytes.length;
        this.file = new DocumentFile(bytes);
        setMetadata(metadata);
    }

    public void setMetadata(DocumentMetadata metadata) {
        this.title = metadata.title();
        this.description = metadata.description();
        this.category = metadata.category();
        this.documentDate = metadata.documentDate();
    }

    @PrePersist
    void onCreate() {
        uploadedAt = Instant.now();
        updatedAt = uploadedAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Customer getOwner() { return owner; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public DocumentCategory getCategory() { return category; }
    public LocalDate getDocumentDate() { return documentDate; }
    public String getFilename() { return filename; }
    public String getContentType() { return contentType; }
    public long getSize() { return size; }
    public byte[] getBytes() { return file.getBytes(); }
    public Instant getUploadedAt() { return uploadedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
