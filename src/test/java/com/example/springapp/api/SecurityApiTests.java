package com.example.springapp.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real logins and sessions, no mocked users. MockMvc's csrf() supplies valid tokens without real
 * cookies; the cookie round trip a browser does is covered by BrowserLoginFlowTests.
 */
@SpringBootTest(properties = {
        "bankapp.admin.email=admin@bank.test",
        "bankapp.admin.password=admin-password-123"})
@Transactional
class SecurityApiTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ---- login cycle ----

    @Test
    void anonymousCallsGet401AsProblemJson() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mvc.perform(get("/api/customers/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts/0000000000")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginMeLogout() throws Exception {
        long id = register("Alice", "Alice@Example.com");

        MockHttpSession session = login("alice@example.com");
        mvc.perform(get("/api/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void loginChangesTheSessionId() throws Exception {
        register("Alice", "alice@example.com");
        MockHttpSession before = new MockHttpSession();
        String oldId = before.getId();

        MvcResult result = mvc.perform(post("/api/auth/login").session(before).with(csrf())
                        .with(request -> { // as if the browser sent this session's cookie
                            request.setRequestedSessionId(oldId);
                            request.setRequestedSessionIdValid(true);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("alice@example.com", PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getRequest().getSession(false).getId()).isNotEqualTo(oldId);
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        register("Alice", "alice@example.com");
        String wrongPassword = mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(loginJson("alice@example.com", "nope-nope-nope")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(loginJson("nobody@example.com", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertThat(wrongPassword).isEqualTo(unknownEmail).contains("Invalid email or password.");
    }

    @Test
    void writesWithoutCsrfTokenAreRejected() throws Exception {
        long id = register("Alice", "alice@example.com");
        MockHttpSession session = login("alice@example.com");

        mvc.perform(post("/api/customers/{id}/accounts", id).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(accountJson()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("CSRF")));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(loginJson("alice@example.com", PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationCannotChooseARoleAndNeedsAStrongEnoughPassword() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Eve","lastName":"X","email":"eve@example.com",
                                 "password":"correct-horse-battery","role":"ADMIN"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Bob","lastName":"X","email":"bob@example.com","password":"short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    // ---- ownership ----

    @Test
    void customersOnlySeeTheirOwnData() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        MockHttpSession alice = login("alice@example.com");
        MockHttpSession bob = login("bob@example.com");
        String aliceAccount = openAccount(alice, aliceId);
        String bobAccount = openAccount(bob, bobId);

        // own data: fine
        mvc.perform(get("/api/customers/{id}", aliceId).session(alice)).andExpect(status().isOk());
        mvc.perform(get("/api/accounts/{n}", aliceAccount).session(alice)).andExpect(status().isOk());
        mvc.perform(post("/api/accounts/{n}/deposits", aliceAccount).session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"amount":100.00}"""))
                .andExpect(status().isCreated());

        // someone else's data: indistinguishable from "does not exist"
        mvc.perform(get("/api/customers/{id}", bobId).session(alice)).andExpect(status().isNotFound());
        mvc.perform(put("/api/customers/{id}", bobId).session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"firstName":"Hacked","lastName":"X","email":"bob@example.com"}"""))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/customers/{id}/accounts", bobId).session(alice)).andExpect(status().isNotFound());
        mvc.perform(post("/api/customers/{id}/accounts", bobId).session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(accountJson()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/customers/{id}/statement", bobId).session(alice)).andExpect(status().isNotFound());
        mvc.perform(get("/api/accounts/{n}", bobAccount).session(alice)).andExpect(status().isNotFound());
        mvc.perform(get("/api/accounts/{n}/transactions", bobAccount).session(alice)).andExpect(status().isNotFound());
        mvc.perform(get("/api/accounts/{n}/statement", bobAccount).param("ids", "1").session(alice))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/accounts/{n}/withdrawals", bobAccount).session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"amount":1.00}"""))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/accounts/{n}", bobAccount).session(alice).with(csrf()))
                .andExpect(status().isNotFound());

        // transfers: only from your own account, but to anyone's
        mvc.perform(post("/api/transfers").session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(transferJson(bobAccount, aliceAccount)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/transfers").session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(transferJson(aliceAccount, bobAccount)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outgoing.accountNumber").value(aliceAccount))
                .andExpect(jsonPath("$.toAccountNumber").value(bobAccount))
                // nothing else about the recipient's account, above all not its balance
                .andExpect(jsonPath("$.incoming").doesNotExist())
                .andExpect(jsonPath("$.*", hasSize(2)));

        // admin-only endpoints
        mvc.perform(get("/api/customers").session(alice)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/customers/{id}", bobId).session(alice).with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    void recipientsAreOtherCustomersOpenAccountsByNameOnly() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        long carolId = register("Carol", "carol@example.com");
        MockHttpSession alice = login("alice@example.com");
        MockHttpSession bob = login("bob@example.com");
        MockHttpSession carol = login("carol@example.com");
        String aliceAccount = openAccount(alice, aliceId);
        String bobAccount = openAccount(bob, bobId);
        String carolClosed = openAccount(carol, carolId);
        mvc.perform(delete("/api/accounts/{n}", carolClosed).session(carol).with(csrf()))
                .andExpect(status().isOk());

        // not her own account, not Carol's closed one, not the admin (who has no accounts anyway)
        mvc.perform(get("/api/transfers/recipients").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].accountNumber").value(bobAccount))
                .andExpect(jsonPath("$[0].firstName").value("Bob"))
                .andExpect(jsonPath("$[0].lastName").value("Smith"))
                .andExpect(jsonPath("$[0].type").value("CHECKING"))
                .andExpect(jsonPath("$[0].currency").value("EUR"))
                // nothing private: no email, balance, status or customer id
                .andExpect(jsonPath("$[0].*", hasSize(5)));

        mvc.perform(get("/api/transfers/recipients").session(bob))
                .andExpect(jsonPath("$[*].accountNumber").value(contains(aliceAccount)));

        mvc.perform(get("/api/transfers/recipients")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminFromConfigSeesEverything() throws Exception {
        long bobId = register("Bob", "bob@example.com");
        String bobAccount = openAccount(login("bob@example.com"), bobId);

        MockHttpSession admin = login("admin@bank.test", "admin-password-123");
        mvc.perform(get("/api/me").session(admin)).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/api/customers").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/customers/{id}", bobId).session(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/accounts/{n}", bobAccount).session(admin)).andExpect(status().isOk());
    }

    @Test
    void apiDocsStayPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    // ---- helpers ----

    private long register(String firstName, String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(firstName, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private MockHttpSession login(String email) throws Exception {
        return login(email, PASSWORD);
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String openAccount(MockHttpSession session, long customerId) throws Exception {
        String body = mvc.perform(post("/api/customers/{id}/accounts", customerId).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(accountJson()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accountNumber");
    }

    private static String registerJson(String firstName, String email) {
        return """
                {"firstName":"%s","lastName":"Smith","email":"%s","password":"%s"}""".formatted(firstName, email, PASSWORD);
    }

    private static String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}""".formatted(email, password);
    }

    private static String accountJson() {
        return """
                {"type":"CHECKING","currency":"EUR"}""";
    }

    private static String transferJson(String from, String to) {
        return """
                {"fromAccountNumber":"%s","toAccountNumber":"%s","amount":10.00,"description":"test"}""".formatted(from, to);
    }
}
