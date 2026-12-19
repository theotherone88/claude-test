package com.example.springapp.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs as an admin, so these tests exercise the banking rules; access rules are in SecurityApiTests. */
@SpringBootTest
@WithMockUser(roles = "ADMIN")
@Transactional // each test is rolled back afterwards
class BankingApiTests {

    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").with(csrf())) // every request carries a valid CSRF token
                .build();
    }

    @Test
    void customerCrud() throws Exception {
        long id = createCustomer("Alice", "alice@example.com");

        mvc.perform(get("/api/customers/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Alice"));

        mvc.perform(put("/api/customers/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alicia","lastName":"Smith","email":"alicia@example.com"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alicia@example.com"));

        mvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mvc.perform(delete("/api/customers/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/customers/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void customersHaveAnOptionalAddressAndOccupation() throws Exception {
        long id = createCustomer("Alice", "alice@example.com");

        // nothing yet after sign-up
        mvc.perform(get("/api/customers/{id}", id))
                .andExpect(jsonPath("$.street").value(nullValue()))
                .andExpect(jsonPath("$.occupation").value(nullValue()));

        mvc.perform(put("/api/customers/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alice","lastName":"Smith","email":"alice@example.com",
                                 "street":"  Hauptstraße 1 ","postalCode":"10115","city":"Berlin",
                                 "country":"Germany","occupation":"Nurse"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.street").value("Hauptstraße 1"));

        mvc.perform(get("/api/customers/{id}", id))
                .andExpect(jsonPath("$.street").value("Hauptstraße 1"))
                .andExpect(jsonPath("$.postalCode").value("10115"))
                .andExpect(jsonPath("$.city").value("Berlin"))
                .andExpect(jsonPath("$.country").value("Germany"))
                .andExpect(jsonPath("$.occupation").value("Nurse"));

        // blank means "not given"; a field left out is cleared, as PUT replaces the whole record
        mvc.perform(put("/api/customers/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alice","lastName":"Smith","email":"alice@example.com",
                                 "city":"Hamburg","occupation":"   "}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Hamburg"))
                .andExpect(jsonPath("$.street").value(nullValue()))
                .andExpect(jsonPath("$.occupation").value(nullValue()));

        mvc.perform(put("/api/customers/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alice","lastName":"Smith","email":"alice@example.com",
                                 "postalCode":"%s"}""".formatted("1".repeat(21))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.postalCode").exists());
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        createCustomer("Alice", "alice@example.com");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(customerJson("Other", "alice@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidBodyListsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"","lastName":"Smith","email":"not-an-email","password":"short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void depositTransferAndStatement() throws Exception {
        String alice = openAccount(createCustomer("Alice", "alice@example.com"));
        String bob = openAccount(createCustomer("Bob", "bob@example.com"));

        mvc.perform(post("/api/accounts/{n}/deposits", alice).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100.00,"description":"Salary"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balanceAfter").value(100.00));

        mvc.perform(post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(alice, bob, "30.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outgoing.type").value("TRANSFER_OUT"))
                .andExpect(jsonPath("$.outgoing.balanceAfter").value(70.00))
                .andExpect(jsonPath("$.toAccountNumber").value(bob))
                .andExpect(jsonPath("$.incoming").doesNotExist());

        mvc.perform(get("/api/accounts/{n}", bob))
                .andExpect(jsonPath("$.balance").value(30.00));

        mvc.perform(get("/api/accounts/{n}", alice))
                .andExpect(jsonPath("$.balance").value(70.00));

        mvc.perform(get("/api/accounts/{n}/transactions", alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void transactionsCanBeSearchedByDescriptionAndSorted() throws Exception {
        String account = openAccount(createCustomer("Alice", "alice@example.com"));
        book(account, "deposits", "100.00", "Salary May");             // balance 100
        book(account, "withdrawals", "30.00", "Groceries REWE");       // 70
        book(account, "withdrawals", "5.00", "groceries 50% off");     // 65
        book(account, "deposits", "20.00", "Refund");                  // 85

        // default: newest first
        mvc.perform(get("/api/accounts/{n}/transactions", account))
                .andExpect(jsonPath("$.content[*].description").value(
                        contains("Refund", "groceries 50% off", "Groceries REWE", "Salary May")));

        // search ignores case and keeps the order
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("q", " GROCER "))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].description").value(contains("groceries 50% off", "Groceries REWE")));

        // % and _ are plain characters, not LIKE wildcards
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("q", "%"))
                .andExpect(jsonPath("$.content[*].description").value(contains("groceries 50% off")));
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("q", "nothing like this"))
                .andExpect(jsonPath("$.totalElements").value(0));

        // each sortable column, both directions
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("sort", "createdAt,asc"))
                .andExpect(jsonPath("$.content[0].description").value("Salary May"));
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("sort", "amount,asc"))
                .andExpect(jsonPath("$.content[*].amount").value(contains(5.0, 20.0, 30.0, 100.0)));
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("sort", "amount,desc"))
                .andExpect(jsonPath("$.content[*].amount").value(contains(100.0, 30.0, 20.0, 5.0)));
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("sort", "balanceAfter,desc"))
                .andExpect(jsonPath("$.content[*].balanceAfter").value(contains(100.0, 85.0, 70.0, 65.0)));
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("sort", "balanceAfter,asc"))
                .andExpect(jsonPath("$.content[*].balanceAfter").value(contains(65.0, 70.0, 85.0, 100.0)));

        // search and sort together
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("q", "groceries").param("sort", "amount,asc"))
                .andExpect(jsonPath("$.content[*].amount").value(contains(5.0, 30.0)));

        // nothing else can be sorted by, e.g. data of the account's owner
        mvc.perform(get("/api/accounts/{n}/transactions", account).param("sort", "account.owner.email,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transferErrors() throws Exception {
        String alice = openAccount(createCustomer("Alice", "alice@example.com"));
        String bob = openAccount(createCustomer("Bob", "bob@example.com"));

        mvc.perform(post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(alice, bob, "500.00")))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(alice, "0000000000", "1.00")))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(alice, bob, "-1.00")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void closingAccountRequiresZeroBalanceAndBlocksFurtherUse() throws Exception {
        long customer = createCustomer("Alice", "alice@example.com");
        String account = openAccount(customer);

        mvc.perform(delete("/api/customers/{id}", customer)).andExpect(status().isConflict());

        mvc.perform(delete("/api/accounts/{n}", account))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mvc.perform(post("/api/accounts/{n}/deposits", account).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":10.00}"""))
                .andExpect(status().isConflict());
    }

    // ---- helpers ----

    private long createCustomer(String firstName, String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(customerJson(firstName, email)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String openAccount(long customerId) throws Exception {
        String body = mvc.perform(post("/api/customers/{id}/accounts", customerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"CHECKING","currency":"EUR"}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accountNumber");
    }

    private void book(String account, String kind, String amount, String description) throws Exception {
        mvc.perform(post("/api/accounts/{n}/" + kind, account).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":%s,"description":"%s"}""".formatted(amount, description)))
                .andExpect(status().isCreated());
    }

    private static String customerJson(String firstName, String email) {
        return """
                {"firstName":"%s","lastName":"Smith","email":"%s","password":"correct-horse-battery"}"""
                .formatted(firstName, email);
    }

    private static String transferJson(String from, String to, String amount) {
        return """
                {"fromAccountNumber":"%s","toAccountNumber":"%s","amount":%s,"description":"test"}"""
                .formatted(from, to, amount);
    }
}
