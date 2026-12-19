package com.example.springapp.service;

import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.exception.DocumentNotFoundException;
import com.example.springapp.exception.FieldValidationException;
import com.example.springapp.model.Customer;
import com.example.springapp.model.CustomerDocument;
import com.example.springapp.model.DocumentCategory;
import com.example.springapp.model.DocumentMetadata;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Customers' uploaded documents. Only PDF, PNG, JPEG and WebP are accepted, recognised from the
 * file's first bytes: a renamed HTML or script file is refused whatever it is called or claims to be.
 */
@Service
@Transactional(readOnly = true)
public class DocumentService {

    /** Most documents one customer may keep. */
    public static final int MAX_DOCUMENTS = 100;

    private final DocumentRepository documents;
    private final CustomerRepository customers;

    public DocumentService(DocumentRepository documents, CustomerRepository customers) {
        this.documents = documents;
        this.customers = customers;
    }

    public List<CustomerDocument> list(Long customerId) {
        return documents.findByOwnerIdOrderByUploadedAtDescIdDesc(customerId);
    }

    public CustomerDocument get(Long customerId, Long documentId) {
        return documents.findByIdAndOwnerId(documentId, customerId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));
    }

    /**
     * Stores a new document. Without a title, the cleaned file name is used.
     */
    @Transactional
    public CustomerDocument upload(Long customerId, String originalFilename, byte[] bytes,
                                   String title, String description, DocumentCategory category, LocalDate documentDate) {
        Customer owner = customers.findById(customerId).orElseThrow(() -> new CustomerNotFoundException(customerId));
        if (bytes.length == 0) {
            throw new FieldValidationException("file", "is empty");
        }
        String contentType = detectType(bytes);
        if (contentType == null) {
            throw new FieldValidationException("file", "must be a PDF, PNG, JPEG or WebP file");
        }
        if (documents.countByOwnerId(customerId) >= MAX_DOCUMENTS) {
            throw new ConflictException("You can keep at most " + MAX_DOCUMENTS + " documents; delete some first");
        }
        String filename = cleanFilename(originalFilename);
        String chosenTitle = title == null || title.isBlank() ? filename : title.strip();
        if (chosenTitle.length() > 200) {
            chosenTitle = chosenTitle.substring(0, 200);
        }
        DocumentMetadata metadata = DocumentMetadata.of(chosenTitle, description, category, documentDate);
        return documents.save(new CustomerDocument(owner, filename, contentType, bytes, metadata));
    }

    @Transactional
    public CustomerDocument update(Long customerId, Long documentId, DocumentMetadata metadata) {
        CustomerDocument document = get(customerId, documentId);
        document.setMetadata(metadata);
        return document;
    }

    @Transactional
    public void delete(Long customerId, Long documentId) {
        documents.delete(get(customerId, documentId));
    }

    /** Removes all of a customer's documents with their files, e.g. when the customer is deleted. */
    @Transactional
    public void deleteAll(Long customerId) {
        documents.deleteAll(list(customerId));
    }

    /** The real type of a file from its signature ("magic bytes"), or null if it is not an accepted type. */
    static String detectType(byte[] b) {
        if (startsWith(b, 0x25, 0x50, 0x44, 0x46, 0x2D)) return "application/pdf";              // %PDF-
        if (startsWith(b, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) return "image/png";
        if (startsWith(b, 0xFF, 0xD8, 0xFF)) return "image/jpeg";
        if (b.length >= 12 && startsWith(b, 0x52, 0x49, 0x46, 0x46)                               // RIFF....WEBP
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        return null;
    }

    private static boolean startsWith(byte[] b, int... signature) {
        if (b.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((b[i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }

    /** The file's own name: no folders (some browsers send them), no control characters, at most 255 characters. */
    static String cleanFilename(String name) {
        String n = name == null ? "" : name;
        n = n.substring(Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\')) + 1);
        n = n.codePoints().filter(c -> !Character.isISOControl(c))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString().strip();
        if (n.isEmpty()) n = "document";
        return n.length() > 255 ? n.substring(n.length() - 255) : n;
    }
}
