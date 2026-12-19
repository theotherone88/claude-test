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

import static org.hamcrest.Matchers.hasSize;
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
