package com.example.springapp.api;

import com.example.springapp.api.dto.DocumentMetadataRequest;
import com.example.springapp.api.dto.DocumentResponse;
import com.example.springapp.model.CustomerDocument;
import com.example.springapp.model.DocumentCategory;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** The logged-in customer's own documents. There is no customer id in the path: it is always the caller's. */
@RestController
@RequestMapping("/api/documents")
@Validated
public class DocumentController {

    private final DocumentService documents;
    private final AccessGuard access;
    private final DataSize maxFileSize;

    public DocumentController(DocumentService documents, AccessGuard access,
                              @Value("${spring.servlet.multipart.max-file-size:10MB}") DataSize maxFileSize) {
        this.documents = documents;
        this.access = access;
        this.maxFileSize = maxFileSize;
    }

    @GetMapping
    public List<DocumentResponse> list() {
        return documents.list(me()).stream().map(DocumentResponse::from).toList();
    }

    @Operation(summary = "Upload a document", description = """
            multipart/form-data with the file and its details. PDF, PNG, JPEG or WebP, up to 10 MB; the type
            is recognised from the file's content. The title defaults to the file name.""")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse upload(@RequestPart("file") MultipartFile file,
                                   @RequestParam(required = false) @Size(max = 200) String title,
                                   @RequestParam(required = false) @Size(max = 2000) String description,
                                   @RequestParam(required = false) DocumentCategory category,
                                   @RequestParam(required = false) @PastOrPresent
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate documentDate) throws IOException {
        // the servlet container enforces this too, while reading the request; checked here as well so it always holds
        if (file.getSize() > maxFileSize.toBytes()) {
            throw new MaxUploadSizeExceededException(maxFileSize.toBytes());
        }
        return DocumentResponse.from(documents.upload(me(), file.getOriginalFilename(), file.getBytes(),
                title, description, category, documentDate));
    }

    @GetMapping("/{id}")
    public DocumentResponse get(@PathVariable Long id) {
        return DocumentResponse.from(documents.get(me(), id));
    }

    @PutMapping("/{id}")
    public DocumentResponse update(@PathVariable Long id, @Valid @RequestBody DocumentMetadataRequest req) {
        return DocumentResponse.from(documents.update(me(), id, req.metadata()));
    }

    @Operation(summary = "The file itself", description = "Shown in the browser, or saved with download=true.")
    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> content(@PathVariable Long id,
                                          @Parameter(description = "Save the file instead of showing it")
                                          @RequestParam(defaultValue = "false") boolean download) {
        CustomerDocument d = documents.get(me(), id);
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(d.getFilename(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                // the type checked at upload, never the browser's claim; X-Content-Type-Options: nosniff comes from Spring Security
                .contentType(MediaType.parseMediaType(d.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noStore()) // personal documents: no copies in caches
                .body(d.getBytes());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        documents.delete(me(), id);
        return ResponseEntity.noContent().build();
    }

    private Long me() {
        return access.currentUser().customerId();
    }
}
