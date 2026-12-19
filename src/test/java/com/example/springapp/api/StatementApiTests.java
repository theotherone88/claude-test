package com.example.springapp.api;

import com.jayway.jsonpath.JsonPath;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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

import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs as an admin, so these tests exercise the banking rules; access rules are in SecurityApiTests. */
@SpringBootTest
@WithMockUser(roles = "ADMIN")
@Transactional
class StatementApiTests {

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
    void statementListsEveryAccountAndTransaction() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String checking = openAccount(alice, "CHECKING");
        String savings = openAccount(alice, "SAVINGS");
        String bob = openAccount(createCustomer("Bob", "bob@example.com"), "CHECKING");

        deposit(checking, "2500.00", "Salary December");
        withdraw(checking, "42.10", "Groceries");
        transfer(checking, savings, "500.00", "Monthly savings");
        transfer(checking, bob, "30.00", "Dinner");

        byte[] pdf = mvc.perform(get("/api/customers/{id}/statement", alice))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(header().string("Content-Disposition", containsString("statement-" + alice + "-")))
                .andReturn().getResponse().getContentAsByteArray();

        String text = textOf(pdf);
        assertThat(text).contains("Account Statement", "Alice Smith", "alice@example.com",
                "Checking account", "Savings account", group(checking), group(savings),
                "Salary December", "Groceries", "Monthly savings", "Dinner",
                "+2,500.00", "-42.10", "-500.00", "-30.00",
                "Closing balance 1,927.90 EUR", "Closing balance 500.00 EUR",
                "Page 1 of 1");
        // Bob's account only shows up on Bob's statement
        assertThat(text).doesNotContain("Bob");
    }

    @Test
    void statementShowsOutgoingsChartPerAccountWithLegend() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String checking = openAccount(alice, "CHECKING");
        String savings = openAccount(alice, "SAVINGS");
        deposit(checking, "1000.00", "Salary");
        deposit(savings, "50.00", "Gift");
        withdraw(checking, "300.00", "Rent");
        withdraw(checking, "100.00", "Groceries");
        withdraw(checking, "100.00", "groceries ");
        transfer(checking, savings, "200.00", "Savings");
        withdraw(checking, "300.00", "");

        String text = textOf(mvc.perform(get("/api/customers/{id}/statement", alice))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(text).contains("OUTGOINGS \u00B7 " + group(checking),
                "Rent 300.00 EUR 30%", "Withdrawal 300.00 EUR 30%",
                "Groceries 200.00 EUR 20%", "Savings 200.00 EUR 20%",
                "Total money out 1,000.00 EUR 100%");
        // the savings account only received money, so it gets no chart
        assertThat(text).doesNotContain("OUTGOINGS \u00B7 " + group(savings));
    }

    @Test
    void longStatementsBreakOntoMorePagesWithHeadersRepeated() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String account = openAccount(alice, "CHECKING");
        for (int i = 1; i <= 90; i++) {
            deposit(account, "10.00", "Deposit number " + i);
        }

        String text = textOf(mvc.perform(get("/api/customers/{id}/statement", alice))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(text).contains("Deposit number 1 ", "Deposit number 90", "(continued)",
                "Closing balance 900.00 EUR");
        assertThat(text).containsPattern("Page 3 of 3");
    }

    @Test
    void periodFilterUsesBalanceBeforeThePeriodAsOpening() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String account = openAccount(alice, "CHECKING");
        deposit(account, "100.00", "Earlier deposit");

        LocalDate tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        String text = textOf(mvc.perform(get("/api/customers/{id}/statement", alice)
                        .param("from", tomorrow.toString())
                        .param("to", tomorrow.plusDays(7).toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(text).contains("No transactions in this period.",
                "Opening balance 100.00 EUR", "Closing balance 100.00 EUR");
        assertThat(text).doesNotContain("Earlier deposit");
    }

    @Test
    void charactersOutsideTheFontDoNotBreakThePdf() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String account = openAccount(alice, "CHECKING");
        deposit(account, "5.00", "Caf\u00e9 \u20ac \uD83C\uDF89 \u5BFF\u53F8\nnext line");

        String text = textOf(mvc.perform(get("/api/customers/{id}/statement", alice))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(text).contains("Caf\u00e9 \u20ac ? ?? next line");
    }

    @Test
    void customerWithoutAccountsStillGetsAStatement() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String text = textOf(mvc.perform(get("/api/customers/{id}/statement", alice))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(text).contains("This customer has no accounts yet.");
    }

    @Test
    void unknownCustomerIsNotFound() throws Exception {
        mvc.perform(get("/api/customers/{id}/statement", 999_999))
                .andExpect(status().isNotFound());
    }

    @Test
    void fromAfterToIsBadRequest() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        mvc.perform(get("/api/customers/{id}/statement", alice)
                        .param("from", "2026-12-31").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());
    }

    // ---- helpers ----

    private static String textOf(byte[] pdf) throws Exception {
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(doc).replaceAll("\\s+", " ");
        }
    }

    private static String group(String accountNumber) {
        return accountNumber.replaceAll("(.{4})(?=.)", "$1 ");
    }

    private long createCustomer(String firstName, String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"Smith","email":"%s","password":"correct-horse-battery"}"""
                                .formatted(firstName, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String openAccount(long customerId, String type) throws Exception {
        String body = mvc.perform(post("/api/customers/{id}/accounts", customerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"%s","currency":"EUR"}""".formatted(type)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accountNumber");
    }

    private void deposit(String account, String amount, String description) throws Exception {
        mvc.perform(post("/api/accounts/{n}/deposits", account).contentType(MediaType.APPLICATION_JSON)
                        .content(moneyJson(amount, description)))
                .andExpect(status().isCreated());
    }

    private void withdraw(String account, String amount, String description) throws Exception {
        mvc.perform(post("/api/accounts/{n}/withdrawals", account).contentType(MediaType.APPLICATION_JSON)
                        .content(moneyJson(amount, description)))
                .andExpect(status().isCreated());
    }

    private void transfer(String from, String to, String amount, String description) throws Exception {
        mvc.perform(post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountNumber":"%s","toAccountNumber":"%s","amount":%s,"description":"%s"}"""
                                .formatted(from, to, amount, description)))
                .andExpect(status().isCreated());
    }

    private static String moneyJson(String amount, String description) {
        // JSON-escape the few characters the tests use
        String desc = description.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        return """
                {"amount":%s,"description":"%s"}""".formatted(amount, desc);
    }
}
