package com.example.springapp.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The flow a browser frontend goes through, over real HTTP with a cookie jar:
 * read XSRF-TOKEN, send it back as X-XSRF-TOKEN, log in, use the session, log out.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BrowserLoginFlowTests {

    @LocalServerPort int port;

    private final CookieManager cookies = new CookieManager();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

    @Test
    void fullBrowserFlow() throws Exception {
        String email = "browser-" + System.nanoTime() + "@example.com";

        HttpResponse<String> anonymous = send("GET", "/api/me", null, null);
        assertThat(anonymous.statusCode()).isEqualTo(401);
        String preLoginToken = cookie("XSRF-TOKEN");
        assertThat(preLoginToken).as("CSRF cookie handed out before login").isNotBlank();

        assertThat(send("POST", "/api/auth/register", """
                {"firstName":"Maria","lastName":"S","email":"%s","password":"correct-horse-battery"}"""
                .formatted(email), null).statusCode())
                .as("a write without the header is refused").isEqualTo(403);
        assertThat(send("POST", "/api/auth/register", """
                {"firstName":"Maria","lastName":"S","email":"%s","password":"correct-horse-battery"}"""
                .formatted(email), preLoginToken).statusCode()).isEqualTo(201);

        HttpResponse<String> login = send("POST", "/api/auth/login", """
                {"email":"%s","password":"correct-horse-battery"}""".formatted(email), preLoginToken);
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.headers().allValues("Set-Cookie"))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("HttpOnly").contains("SameSite=Lax"));
        String token = cookie("XSRF-TOKEN");
        assertThat(token).as("new CSRF token after login").isNotBlank().isNotEqualTo(preLoginToken);

        // logging in again with a session already open hands out a new session id (session fixation)
        String sessionId = cookie("JSESSIONID");
        assertThat(send("POST", "/api/auth/login", """
                {"email":"%s","password":"correct-horse-battery"}""".formatted(email), token).statusCode()).isEqualTo(200);
        assertThat(cookie("JSESSIONID")).isNotBlank().isNotEqualTo(sessionId);
        token = cookie("XSRF-TOKEN");

        HttpResponse<String> me = send("GET", "/api/me", null, null);
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(me.body()).contains(email);
        String id = me.body().replaceAll(".*\"id\":(\\d+).*", "$1");

        String account = """
                {"type":"CHECKING","currency":"EUR"}""";
        assertThat(send("POST", "/api/customers/" + id + "/accounts", account, preLoginToken).statusCode())
                .as("the pre-login token no longer works").isEqualTo(403);
        assertThat(send("POST", "/api/customers/" + id + "/accounts", account, token).statusCode()).isEqualTo(201);

        assertThat(send("POST", "/api/auth/logout", null, token).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/api/me", null, null).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> send(String method, String path, String json, String csrfToken) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (json != null) req.header("Content-Type", "application/json");
        if (csrfToken != null) req.header("X-XSRF-TOKEN", csrfToken);
        req.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String cookie(String name) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals(name))
                .map(HttpCookie::getValue)
                .findFirst().orElse(null);
    }
}
