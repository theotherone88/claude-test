package com.example.springapp.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 401 and 403 answers from the security filters, in the same problem+json shape the
 * controllers use, instead of a login page redirect or a browser Basic-auth popup.
 */
final class ProblemResponses {

    private ProblemResponses() {
    }

    static AuthenticationEntryPoint unauthorized() {
        return (request, response, ex) ->
                write(response, 401, "Unauthorized", "Log in to use this endpoint.");
    }

    static AccessDeniedHandler forbidden() {
        return (request, response, ex) -> {
            String detail = ex instanceof CsrfException
                    ? "Missing or invalid CSRF token. Send the XSRF-TOKEN cookie's value in the X-XSRF-TOKEN header."
                    : "You are not allowed to do this.";
            write(response, 403, "Forbidden", detail);
        };
    }

    /** Only fixed texts are written, so no JSON escaping is needed. */
    private static void write(HttpServletResponse response, int status, String title, String detail)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("""
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s"}""".formatted(title, status, detail));
    }
}
