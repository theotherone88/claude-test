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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.hamcrest.Matchers.nullValue;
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

    // ---- changing password and email ----

    @Test
    void passwordChangeNeedsTheCurrentPassword() throws Exception {
        register("Alice", "alice@example.com");
        MockHttpSession alice = login("alice@example.com");

        mvc.perform(put("/api/me/password").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson("wrong-password-123", "a-brand-new-password")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").value("is not correct"));
        mvc.perform(put("/api/me/password").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson(PASSWORD, "too-short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());
        mvc.perform(put("/api/me/password").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson(PASSWORD, PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").value("must differ from your current password"));
        mvc.perform(put("/api/me/password").session(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson(PASSWORD, "a-brand-new-password")))
                .andExpect(status().isForbidden()); // no CSRF token

        mvc.perform(put("/api/me/password").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson(PASSWORD, "a-brand-new-password")))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("alice@example.com", PASSWORD))).andExpect(status().isUnauthorized());
        login("alice@example.com", "a-brand-new-password");
    }

    @Test
    void emailChangeNeedsThePasswordAndAFreeEmail() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        register("Bob", "bob@example.com");
        MockHttpSession alice = login("alice@example.com");

        mvc.perform(put("/api/me/email").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson("wrong-password-123", "alice@new.example")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").value("is not correct"));
        mvc.perform(put("/api/me/email").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson(PASSWORD, "Bob@Example.com")))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/me/email").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson(PASSWORD, "not-an-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        mvc.perform(put("/api/me/email").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson(PASSWORD, "Alice@New.Example")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@new.example"));
        // the same session carries on, now under the new email
        mvc.perform(get("/api/me").session(alice))
                .andExpect(jsonPath("$.id").value(aliceId))
                .andExpect(jsonPath("$.email").value("alice@new.example"));
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("alice@example.com", PASSWORD))).andExpect(status().isUnauthorized());
        login("alice@new.example");
    }

    @Test
    void profileUpdateCannotChangeTheEmailWithoutThePassword() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        MockHttpSession alice = login("alice@example.com");
        String profile = """
                {"firstName":"Alice","lastName":"Smith","email":"%s","city":"Berlin"}""";

        mvc.perform(put("/api/customers/{id}", aliceId).session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(profile.formatted("sneaky@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());
        // same email (in any case) is fine
        mvc.perform(put("/api/customers/{id}", aliceId).session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(profile.formatted("ALICE@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Berlin"));
        // admins still may
        mvc.perform(put("/api/customers/{id}", aliceId).session(login("admin@bank.test", "admin-password-123")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(profile.formatted("alice@corrected.example")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@corrected.example"));
    }

    // ---- download my data ----

    @Test
    void dataExportHasEverythingOfMineAndNothingElse() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        MockHttpSession alice = login("alice@example.com");
        MockHttpSession bob = login("bob@example.com");
        String aliceAccount = openAccount(alice, aliceId);
        String bobAccount = openAccount(bob, bobId);
        mvc.perform(post("/api/accounts/{n}/deposits", aliceAccount).session(login("admin@bank.test", "admin-password-123"))
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100}")).andExpect(status().isCreated());
        mvc.perform(post("/api/transfers").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(transferJson(aliceAccount, bobAccount))).andExpect(status().isCreated());
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(bobAccount, "Bob"))).andExpect(status().isCreated());

        mvc.perform(get("/api/me/export").session(alice))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment; filename=\"my-data-")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.customer.id").value(aliceId))
                .andExpect(jsonPath("$.customer.email").value("alice@example.com"))
                .andExpect(jsonPath("$.customer.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.customer.password").doesNotExist())
                .andExpect(jsonPath("$.accounts", hasSize(1)))
                .andExpect(jsonPath("$.accounts[0].accountNumber").value(aliceAccount))
                .andExpect(jsonPath("$.accounts[0].transactions", hasSize(2)))
                .andExpect(jsonPath("$.accounts[0].transactions[0].type").value("DEPOSIT"))
                .andExpect(jsonPath("$.accounts[0].transactions[0].counterpartyAccountNumber").value(nullValue()))
                .andExpect(jsonPath("$.accounts[0].transactions[1].type").value("TRANSFER_OUT"))
                .andExpect(jsonPath("$.accounts[0].transactions[1].counterpartyAccountNumber").value(bobAccount))
                .andExpect(jsonPath("$.payees[0].nickname").value("Bob"))
                .andExpect(jsonPath("$.exportedAt").exists());

        // Bob's export is his own: his account, the money he received, no payees
        mvc.perform(get("/api/me/export").session(bob))
                .andExpect(jsonPath("$.customer.id").value(bobId))
                .andExpect(jsonPath("$.accounts[0].accountNumber").value(bobAccount))
                .andExpect(jsonPath("$.accounts[0].transactions[0].type").value("TRANSFER_IN"))
                .andExpect(jsonPath("$.payees", hasSize(0)));

        mvc.perform(get("/api/me/export")).andExpect(status().isUnauthorized());
    }

    // ---- saved payees ----

    @Test
    void payeesAreSavedListedAndRemovedPerCustomer() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        MockHttpSession alice = login("alice@example.com");
        MockHttpSession bob = login("bob@example.com");
        openAccount(alice, aliceId);
        String bobAccount = openAccount(bob, bobId);

        String body = mvc.perform(post("/api/payees").session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(payeeJson(" " + bobAccount + " ", "  Brother Bob ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nickname").value("Brother Bob"))
                .andExpect(jsonPath("$.accountNumber").value(bobAccount))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.open").value(true))
                // no owner name: an account number must not reveal who owns it
                .andExpect(jsonPath("$.*", hasSize(5)))
                .andReturn().getResponse().getContentAsString();
        long payeeId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(get("/api/payees").session(alice))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(payeeId));
        // payees are private to whoever saved them
        mvc.perform(get("/api/payees").session(bob)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(delete("/api/payees/{id}", payeeId).session(bob).with(csrf())).andExpect(status().isNotFound());

        mvc.perform(delete("/api/payees/{id}", payeeId).session(alice).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/payees").session(alice)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/payees")).andExpect(status().isUnauthorized());
    }

    @Test
    void payeesRefuseOwnClosedUnknownAndDuplicateAccounts() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        MockHttpSession alice = login("alice@example.com");
        MockHttpSession bob = login("bob@example.com");
        String aliceAccount = openAccount(alice, aliceId);
        String bobAccount = openAccount(bob, bobId);
        String bobClosed = openAccount(bob, bobId);
        mvc.perform(delete("/api/accounts/{n}", bobClosed).session(bob).with(csrf())).andExpect(status().isOk());

        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(aliceAccount, "Me"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(bobClosed, "Old Bob"))).andExpect(status().isConflict());
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson("0000000000", "Nobody"))).andExpect(status().isNotFound());
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(bobAccount, " "))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nickname").exists());

        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(bobAccount, "Bob"))).andExpect(status().isCreated());
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(bobAccount, "Bob again"))).andExpect(status().isConflict());
    }

    @Test
    void deletingACustomerRemovesTheirPayees() throws Exception {
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        MockHttpSession alice = login("alice@example.com");
        String bobAccount = openAccount(login("bob@example.com"), bobId);
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(payeeJson(bobAccount, "Bob"))).andExpect(status().isCreated());

        // Alice has no accounts of her own, so she may be deleted; her payee must not block that
        mvc.perform(delete("/api/customers/{id}", aliceId).session(login("admin@bank.test", "admin-password-123")).with(csrf()))
                .andExpect(status().isNoContent());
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

    private static String passwordJson(String current, String next) {
        return """
                {"currentPassword":"%s","newPassword":"%s"}""".formatted(current, next);
    }

    private static String emailJson(String password, String email) {
        return """
                {"currentPassword":"%s","email":"%s"}""".formatted(password, email);
    }

    private static String payeeJson(String accountNumber, String nickname) {
        return """
                {"accountNumber":"%s","nickname":"%s"}""".formatted(accountNumber, nickname);
    }

    private static String transferJson(String from, String to) {
        return """
                {"fromAccountNumber":"%s","toAccountNumber":"%s","amount":10.00,"description":"test"}""".formatted(from, to);
    }
}
