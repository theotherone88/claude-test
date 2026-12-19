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

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api/cards: a checking account's debit card, frozen, unfrozen, reported lost and replaced. */
@SpringBootTest(properties = "bankapp.demo-data.enabled=false")
@Transactional
class CardApiTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired WebApplicationContext context;
    MockMvc mvc;
    MockHttpSession alice;
    long aliceId;
    String aliceChecking;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        aliceId = register("Alice", "alice@example.com");
        alice = login("alice@example.com");
        aliceChecking = openAccount(alice, aliceId, "CHECKING");
    }

    @Test
    void aCheckingAccountComesWithACardAndASavingsAccountDoesNot() throws Exception {
        openAccount(alice, aliceId, "SAVINGS");
        mvc.perform(get("/api/cards").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].accountNumber").value(aliceChecking))
                .andExpect(jsonPath("$[0].accountType").value("CHECKING"))
                .andExpect(jsonPath("$[0].cardholderName").value("Alice Smith"))
                .andExpect(jsonPath("$[0].last4").value(matchesPattern("\\d{4}")))
                .andExpect(jsonPath("$[0].canOrderReplacement").value(false))
                .andExpect(jsonPath("$[0].replacesLast4").value(nullValue()));
    }

    @Test
    void freezeAndUnfreeze() throws Exception {
        long card = firstCardId();
        action(card, "freeze").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FROZEN"));
        action(card, "freeze").andExpect(status().isConflict());
        action(card, "unfreeze").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        action(card, "unfreeze").andExpect(status().isConflict());
    }

    @Test
    void aLostCardIsBlockedForGoodAndCanBeReplacedOnce() throws Exception {
        long card = firstCardId();
        action(card, "freeze").andExpect(status().isOk());
        action(card, "report-lost")   // a frozen card can be reported lost too
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"))
                .andExpect(jsonPath("$.lostAt").isNotEmpty())
                .andExpect(jsonPath("$.canOrderReplacement").value(true));
        action(card, "unfreeze").andExpect(status().isConflict());
        action(card, "freeze").andExpect(status().isConflict());
        action(card, "report-lost").andExpect(status().isConflict());

        String lostLast4 = JsonPath.read(mvc.perform(get("/api/cards").session(alice))
                .andReturn().getResponse().getContentAsString(), "$[0].last4");
        action(card, "replacement")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.accountNumber").value(aliceChecking))
                .andExpect(jsonPath("$.replacesLast4").value(lostLast4));
        action(card, "replacement").andExpect(status().isConflict());

        // the new card first, the lost one after it, no longer offering a replacement
        mvc.perform(get("/api/cards").session(alice))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[1].status").value("LOST"))
                .andExpect(jsonPath("$[1].canOrderReplacement").value(false));
    }

    @Test
    void closingTheAccountCancelsItsCardsAndStopsReplacements() throws Exception {
        String second = openAccount(alice, aliceId, "CHECKING");
        List<Number> ids = JsonPath.read(mvc.perform(get("/api/cards").session(alice))
                .andReturn().getResponse().getContentAsString(), "$[?(@.accountNumber == '%s')].id".formatted(second));
        long lost = ids.getFirst().longValue();
        action(lost, "report-lost").andExpect(status().isOk());
        mvc.perform(delete("/api/accounts/{n}", second).session(alice).with(csrf())).andExpect(status().isOk());

        action(lost, "replacement").andExpect(status().isConflict());
        mvc.perform(delete("/api/accounts/{n}", aliceChecking).session(alice).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/cards").session(alice))
                .andExpect(jsonPath("$[?(@.accountNumber == '%s')].status".formatted(aliceChecking)).value("CANCELLED"))
                .andExpect(jsonPath("$[?(@.accountNumber == '%s')].status".formatted(second)).value("LOST"));
    }

    @Test
    void someoneElsesCardIsNotFound() throws Exception {
        long card = firstCardId();
        register("Bob", "bob@example.com");
        MockHttpSession bob = login("bob@example.com");
        mvc.perform(get("/api/cards").session(bob)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(post("/api/cards/{id}/freeze", card).session(bob).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/api/cards/{id}/report-lost", card).session(bob).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/cards")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/cards/{id}/freeze", card).session(alice)).andExpect(status().isForbidden()); // no CSRF token
    }

    @Test
    void cardsAreInTheDataExportWithoutFullNumbers() throws Exception {
        mvc.perform(get("/api/me/export").session(alice))
                .andExpect(jsonPath("$.cards", hasSize(1)))
                .andExpect(jsonPath("$.cards[0].last4").value(matchesPattern("\\d{4}")))
                .andExpect(jsonPath("$.cards[0].status").value("ACTIVE"));
    }

    // ---- helpers ----

    private ResultActions action(long cardId, String action) throws Exception {
        return mvc.perform(post("/api/cards/{id}/" + action, cardId).session(alice).with(csrf()));
    }

    private long firstCardId() throws Exception {
        String body = mvc.perform(get("/api/cards").session(alice)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$[0].id")).longValue();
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
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}""".formatted(email, PASSWORD)))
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
