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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The daily limit on money sent to other customers, with a small limit so the tests stay readable. */
@SpringBootTest(properties = {
        "bankapp.transfer.daily-limit=100",
        "bankapp.demo-data.enabled=false",
        "bankapp.admin.email=admin@bank.test",
        "bankapp.admin.password=admin-password-123"})
@Transactional
class TransferLimitTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired WebApplicationContext context;
    MockMvc mvc;
    MockHttpSession alice;
    String aliceMain;
    String aliceSavings;
    String bobAccount;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        alice = login("alice@example.com", PASSWORD);
        MockHttpSession bob = login("bob@example.com", PASSWORD);
        aliceMain = openAccount(alice, aliceId);
        aliceSavings = openAccount(alice, aliceId);
        bobAccount = openAccount(bob, bobId);
        // the admin puts money in, so the limit and not the balance is what stops the transfers
        mvc.perform(post("/api/accounts/{n}/deposits", aliceMain).session(login("admin@bank.test", "admin-password-123"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":1000}"))
                .andExpect(status().isCreated());
    }

    @Test
    void paymentsToOthersAreLimitedPerDay() throws Exception {
        transfer(aliceMain, bobAccount, "60.00").andExpect(status().isCreated());
        transfer(aliceMain, bobAccount, "40.00").andExpect(status().isCreated());

        transfer(aliceMain, bobAccount, "0.01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Daily limit reached"))
                .andExpect(jsonPath("$.limit").value(100))
                .andExpect(jsonPath("$.remaining").value(0))
                .andExpect(jsonPath("$.currency").value("EUR"));

        mvc.perform(get("/api/transfers/limit").param("currency", "EUR").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(100))
                .andExpect(jsonPath("$.usedToday").value(100.00))
                .andExpect(jsonPath("$.remainingToday").value(0));
    }

    @Test
    void aTransferOverTheRemainingAllowanceIsRefusedWhole() throws Exception {
        transfer(aliceMain, bobAccount, "70.00").andExpect(status().isCreated());

        transfer(aliceMain, bobAccount, "30.01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.remaining").value(30.00));
        // nothing was taken for the refused one
        mvc.perform(get("/api/transfers/limit").param("currency", "EUR").session(alice))
                .andExpect(jsonPath("$.usedToday").value(70.00))
                .andExpect(jsonPath("$.remainingToday").value(30.00));
    }

    @Test
    void movingMoneyBetweenOwnAccountsDoesNotCount() throws Exception {
        transfer(aliceMain, aliceSavings, "500.00").andExpect(status().isCreated());

        mvc.perform(get("/api/transfers/limit").param("currency", "EUR").session(alice))
                .andExpect(jsonPath("$.usedToday").value(0))
                .andExpect(jsonPath("$.remainingToday").value(100));
        transfer(aliceMain, bobAccount, "100.00").andExpect(status().isCreated());
    }

    @Test
    void limitNeedsALoginAndAValidCurrency() throws Exception {
        mvc.perform(get("/api/transfers/limit").param("currency", "EUR")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/transfers/limit").param("currency", "euro").session(alice)).andExpect(status().isBadRequest());
    }

    // ---- helpers ----

    private org.springframework.test.web.servlet.ResultActions transfer(String from, String to, String amount) throws Exception {
        return mvc.perform(post("/api/transfers").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fromAccountNumber":"%s","toAccountNumber":"%s","amount":%s}""".formatted(from, to, amount)));
    }

    private long register(String firstName, String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"Smith","email":"%s","password":"%s"}"""
                                .formatted(firstName, email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}""".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String openAccount(MockHttpSession session, long customerId) throws Exception {
        String body = mvc.perform(post("/api/customers/{id}/accounts", customerId).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"type":"CHECKING","currency":"EUR"}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accountNumber");
    }
}
