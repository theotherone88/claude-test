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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/insights: money in and out, balances and top payees of the logged-in customer. */
@SpringBootTest(properties = {
        "bankapp.demo-data.enabled=false",
        "bankapp.statement.time-zone=UTC",
        "bankapp.admin.email=admin@bank.test",
        "bankapp.admin.password=admin-password-123"})
@Transactional
class InsightsApiTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired WebApplicationContext context;
    MockMvc mvc;
    MockHttpSession alice;
    String aliceMain;
    String aliceSavings;
    String bobAccount;
    String carolAccount;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        long aliceId = register("Alice", "alice@example.com");
        long bobId = register("Bob", "bob@example.com");
        long carolId = register("Carol", "carol@example.com");
        alice = login("alice@example.com");
        aliceMain = openAccount(alice, aliceId, "CHECKING");
        aliceSavings = openAccount(alice, aliceId, "SAVINGS");
        bobAccount = openAccount(login("bob@example.com"), bobId, "CHECKING");
        carolAccount = openAccount(login("carol@example.com"), carolId, "CHECKING");

        MockHttpSession admin = login("admin@bank.test", "admin-password-123");
        mvc.perform(post("/api/accounts/{n}/deposits", aliceMain).session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":1000}"))
                .andExpect(status().isCreated());
    }

    @Test
    void countsMoneyInAndOutButNotMovesBetweenOwnAccounts() throws Exception {
        transfer(aliceMain, aliceSavings, "300.00");   // her own: not spending
        transfer(aliceMain, bobAccount, "50.00");
        transfer(aliceMain, bobAccount, "25.00");
        transfer(aliceMain, carolAccount, "60.00");
        mvc.perform(post("/api/accounts/{n}/withdrawals", aliceMain).session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":15}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/payees").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"%s\",\"nickname\":\"Bobby\"}".formatted(bobAccount)))
                .andExpect(status().isCreated());

        String thisMonth = YearMonth.now(ZoneOffset.UTC).toString();
        String today = LocalDate.now(ZoneOffset.UTC).toString();
        mvc.perform(get("/api/insights").param("months", "3").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.to").value(today))
                .andExpect(jsonPath("$.months", hasSize(3)))
                .andExpect(jsonPath("$.months[0].moneyIn").value(0))
                .andExpect(jsonPath("$.months[2].month").value(thisMonth))
                .andExpect(jsonPath("$.months[2].moneyIn").value(1000.00))
                .andExpect(jsonPath("$.months[2].moneyOut").value(150.00))
                .andExpect(jsonPath("$.months[2].net").value(850.00))
                // checking first, then savings; opening point plus today's closing balance
                .andExpect(jsonPath("$.balances", hasSize(2)))
                .andExpect(jsonPath("$.balances[0].accountNumber").value(aliceMain))
                .andExpect(jsonPath("$.balances[0].points[0].balance").value(0))
                .andExpect(jsonPath("$.balances[0].points[-1].date").value(today))
                .andExpect(jsonPath("$.balances[0].points[-1].balance").value(550.00))
                .andExpect(jsonPath("$.balances[1].points[-1].balance").value(300.00))
                // Bob's two transfers add up past Carol's one; the saved nickname wins over the name
                .andExpect(jsonPath("$.topPayees", hasSize(2)))
                .andExpect(jsonPath("$.topPayees[0].name").value("Bobby"))
                .andExpect(jsonPath("$.topPayees[0].saved").value(true))
                .andExpect(jsonPath("$.topPayees[0].total").value(75.00))
                .andExpect(jsonPath("$.topPayees[0].count").value(2))
                .andExpect(jsonPath("$.topPayees[1].name").value("Carol Smith"))
                .andExpect(jsonPath("$.topPayees[1].saved").value(false));
    }

    @Test
    void theReceiverSeesTransfersAsMoneyIn() throws Exception {
        transfer(aliceMain, bobAccount, "40.00");
        mvc.perform(get("/api/insights").param("months", "1").session(login("bob@example.com")))
                .andExpect(jsonPath("$.months[0].moneyIn").value(40.00))
                .andExpect(jsonPath("$.months[0].moneyOut").value(0))
                .andExpect(jsonPath("$.topPayees", hasSize(0)));
    }

    @Test
    void rejectsBadParametersAndAnonymousCallers() throws Exception {
        mvc.perform(get("/api/insights")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/insights").param("months", "0").session(alice)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/insights").param("months", "25").session(alice)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/insights").param("currency", "USD").session(alice)).andExpect(status().isBadRequest());
    }

    // ---- helpers ----

    private void transfer(String from, String to, String amount) throws Exception {
        ResultActions r = mvc.perform(post("/api/transfers").session(alice).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"fromAccountNumber":"%s","toAccountNumber":"%s","amount":%s}""".formatted(from, to, amount)));
        r.andExpect(status().isCreated());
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

    private MockHttpSession login(String email) throws Exception {
        return login(email, PASSWORD);
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}""".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String openAccount(MockHttpSession session, long customerId, String type) throws Exception {
        String body = mvc.perform(post("/api/customers/{id}/accounts", customerId).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"type":"%s","currency":"EUR"}""".formatted(type)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accountNumber");
    }
}
