package com.example.springapp.api;

import com.example.springapp.api.dto.DataExport;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.DataExportService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneOffset;

/** "Download my data": the logged-in customer's own data, never anyone else's. */
@RestController
public class MyDataController {

    private final DataExportService exports;
    private final AccessGuard access;

    public MyDataController(DataExportService exports, AccessGuard access) {
        this.exports = exports;
        this.access = access;
    }

    @Operation(summary = "Download all your data", description = """
            Profile, accounts with their full history, and saved payees, as a JSON file (GDPR right of access
            and data portability). The password is never included.""")
    @GetMapping(value = "/api/me/export", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DataExport> export() {
        String filename = "my-data-" + LocalDate.now(ZoneOffset.UTC) + ".json";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                // personal data: do not let browsers or proxies keep a copy
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(exports.export(access.currentUser().customerId()));
    }
}
