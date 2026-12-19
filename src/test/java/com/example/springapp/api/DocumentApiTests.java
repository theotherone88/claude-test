package com.example.springapp.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Customers' own documents: upload, details, the file itself, and who may see them. */
@SpringBootTest(properties = {
        "bankapp.demo-data.enabled=false",
        "bankapp.admin.email=admin@bank.test",
        "bankapp.admin.password=admin-password-123"})
@Transactional
class DocumentApiTests {

    private static final String PASSWORD = "correct-horse-battery";
    private static final byte[] PDF = "%PDF-1.7\n1 0 obj <<>> endobj\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @Autowired WebApplicationContext context;
    MockMvc mvc;
    MockHttpSession alice;
    MockHttpSession bob;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        register("Alice", "alice@example.com");
        register("Bob", "bob@example.com");
        alice = login("alice@example.com");
        bob = login("bob@example.com");
    }

    @Test
    void uploadListShowAndChangeTheDetails() throws Exception {
        String body = upload(alice, file("payslip-march.pdf", "text/plain", PDF), "  March payslip ", "From work", "INCOME", "2026-03-31")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("March payslip"))
                .andExpect(jsonPath("$.description").value("From work"))
                .andExpect(jsonPath("$.category").value("INCOME"))
                .andExpect(jsonPath("$.documentDate").value("2026-03-31"))
                .andExpect(jsonPath("$.filename").value("payslip-march.pdf"))
                // what the bytes are, not what the browser said
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.size").value(PDF.length))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(get("/api/documents").session(alice))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(id));

        mvc.perform(put("/api/documents/{id}", id).session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Payslip March 2026","category":"TAX"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Payslip March 2026"))
                .andExpect(jsonPath("$.category").value("TAX"))
                // a PUT replaces: left-out details are cleared
                .andExpect(jsonPath("$.description").value(nullValue()))
                .andExpect(jsonPath("$.documentDate").value(nullValue()));

        mvc.perform(put("/api/documents/{id}", id).session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" ","category":"TAX","documentDate":"2999-01-01"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.documentDate").exists());
    }

    @Test
    void theFileComesBackAsUploadedWithSafeHeaders() throws Exception {
        long id = uploadedId(alice, file("C:\\Users\\alice\\scan.png", "image/png", PNG));

        mvc.perform(get("/api/documents/{id}", id).session(alice))
                .andExpect(jsonPath("$.filename").value("scan.png")) // folders a browser may send are dropped
                .andExpect(jsonPath("$.title").value("scan.png"))    // the title defaults to the file name
                .andExpect(jsonPath("$.category").value("OTHER"));

        mvc.perform(get("/api/documents/{id}/content", id).session(alice))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG))
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        mvc.perform(get("/api/documents/{id}/content", id).param("download", "true").session(alice))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("scan.png")));
    }

    @Test
    void documentsArePrivateToTheirOwner() throws Exception {
        long id = uploadedId(alice, file("passport.pdf", "application/pdf", PDF));

        mvc.perform(get("/api/documents").session(bob)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/documents/{id}", id).session(bob)).andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/{id}/content", id).session(bob)).andExpect(status().isNotFound());
        mvc.perform(put("/api/documents/{id}", id).session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"mine now\",\"category\":\"OTHER\"}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/documents/{id}", id).session(bob).with(csrf())).andExpect(status().isNotFound());

        mvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/documents/{id}/content", id)).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyRealPdfAndImageFilesAreAccepted() throws Exception {
        // an HTML page named and labelled as a PDF is still HTML
        upload(alice, file("invoice.pdf", "application/pdf", "<html><script>alert(1)</script></html>".getBytes()), null, null, null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.file").value("must be a PDF, PNG, JPEG or WebP file"));
        upload(alice, file("drawing.svg", "image/svg+xml", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes()), null, null, null, null)
                .andExpect(status().isBadRequest());
        upload(alice, file("empty.pdf", "application/pdf", new byte[0]), null, null, null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.file").value("is empty"));
        upload(alice, file("doc.pdf", "application/pdf", PDF), null, null, "SECRET", null)
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/documents").session(alice)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void filesOverTenMegabytesAreRefused() throws Exception {
        byte[] big = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(PDF, 0, big, 0, PDF.length);
        upload(alice, file("huge.pdf", "application/pdf", big), null, null, null, null)
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void uploadsNeedTheCsrfTokenAndDeletingRemovesTheFile() throws Exception {
        mvc.perform(multipart("/api/documents").file(file("a.pdf", "application/pdf", PDF)).session(alice))
                .andExpect(status().isForbidden());

        long id = uploadedId(alice, file("a.pdf", "application/pdf", PDF));
        mvc.perform(delete("/api/documents/{id}", id).session(alice).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/documents/{id}/content", id).session(alice)).andExpect(status().isNotFound());
    }

    @Test
    void documentsAppearInTheDataExportWithoutTheirContent() throws Exception {
        upload(alice, file("lease.pdf", "application/pdf", PDF), "Lease", "Flat in Berlin", "CONTRACT", null)
                .andExpect(status().isCreated());

        mvc.perform(get("/api/me/export").session(alice))
                .andExpect(jsonPath("$.documents", hasSize(1)))
                .andExpect(jsonPath("$.documents[0].title").value("Lease"))
                .andExpect(jsonPath("$.documents[0].description").value("Flat in Berlin"))
                .andExpect(jsonPath("$.documents[0].filename").value("lease.pdf"))
                .andExpect(jsonPath("$.documents[0].content").doesNotExist());
    }

    // ---- helpers ----

    private static MockMultipartFile file(String name, String contentType, byte[] bytes) {
        return new MockMultipartFile("file", name, contentType, bytes);
    }

    private ResultActions upload(MockHttpSession session, MockMultipartFile file,
                                 String title, String description, String category, String date) throws Exception {
        MockMultipartHttpServletRequestBuilder req = multipart("/api/documents").file(file);
        if (title != null) req.param("title", title);
        if (description != null) req.param("description", description);
        if (category != null) req.param("category", category);
        if (date != null) req.param("documentDate", date);
        return mvc.perform(req.session(session).with(csrf()));
    }

    private long uploadedId(MockHttpSession session, MockMultipartFile file) throws Exception {
        String body = upload(session, file, null, null, null, null)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void register(String firstName, String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"Smith","email":"%s","password":"%s"}"""
                                .formatted(firstName, email, PASSWORD)))
                .andExpect(status().isCreated());
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}""".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
