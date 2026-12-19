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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
        mvc.perform(put("/api/customers/{id}", alice).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Alice","lastName":"Smith","email":"alice@example.com",
                         "street":"Hauptstraße 1","postalCode":"10115","city":"Berlin","country":"Germany",
                         "occupation":"Nurse"}"""))
                .andExpect(status().isOk());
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
        assertThat(text).containsSubsequence("Alice Smith", "Hauptstraße 1", "10115 Berlin", "Germany",
                "alice@example.com", "Occupation: Nurse");
        assertThat(text).contains("The Bank of Milk Snatcher Thatcher", "Account Statement", "Alice Smith", "alice@example.com",
                "Checking account", "Savings account", group(checking), group(savings),
                "Salary December", "Groceries", "Monthly savings", "Dinner",
                "+2,500.00", "-42.10", "-500.00", "-30.00",
                "Closing balance 1,927.90 EUR", "Closing balance 500.00 EUR",
                "Page 1 of ");
        // Bob's account only shows up on Bob's statement
        assertThat(text).doesNotContain("Bob");
    }

    @Test
    void transactionsAreListedNewestFirstBetweenClosingAndOpeningBalance() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String checking = openAccount(alice, "CHECKING");
        deposit(checking, "100.00", "First booking");
        withdraw(checking, "10.00", "Second booking");
        deposit(checking, "5.00", "Third booking");

        String text = textOf(mvc.perform(get("/api/customers/{id}/statement", alice))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        // the account table, not the summary above it
        String table = text.substring(text.indexOf("Closing balance"));
        assertThat(table).containsSubsequence(
                "Closing balance 95.00 EUR",
                "Third booking", "95.00",
                "Second booking", "90.00",
                "First booking", "100.00",
                "Opening balance 0.00 EUR");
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
    void selectionStatementListsOnlyThePickedTransactions() throws Exception {
        long alice = createCustomer("Alice", "alice@example.com");
        String checking = openAccount(alice, "CHECKING");
        String savings = openAccount(alice, "SAVINGS");
        deposit(checking, "1000.00", "Salary");
        withdraw(checking, "40.00", "Groceries");
        withdraw(checking, "15.50", "Cinema");
        deposit(checking, "20.00", "Refund");
        deposit(savings, "5.00", "Savings deposit");
        List<Integer> ids = JsonPath.read(mvc.perform(get("/api/accounts/{n}/transactions", checking)
                        .param("sort", "createdAt,asc"))
                .andReturn().getResponse().getContentAsString(), "$.content[*].id");
        int salary = ids.get(0), groceries = ids.get(1), cinema = ids.get(2), refund = ids.get(3);

        String text = textOf(mvc.perform(get("/api/accounts/{n}/statement", checking)
                        .param("ids", refund + "," + groceries + "," + cinema))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("selected-transactions-" + checking)))
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(text).contains("Selected Transactions", "SELECTED 3 transactions",
                "ENTRIES", "+20.00", "-55.50", "Net of selected transactions -35.50 EUR");
        // newest first
        assertThat(text).containsSubsequence("Refund", "Cinema", "Groceries");
        // not picked, another account, and no balances that only make sense for a whole period
        assertThat(text).doesNotContain("Salary", "Savings deposit", "Opening balance", "Closing balance",
                "Occupation"); // Alice gave no occupation here

        // a transaction of another account is unknown here, even of the same customer
        int otherAccount = JsonPath.read(mvc.perform(get("/api/accounts/{n}/transactions", savings))
                .andReturn().getResponse().getContentAsString(), "$.content[0].id");
        mvc.perform(get("/api/accounts/{n}/statement", checking).param("ids", salary + "," + otherAccount))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/accounts/{n}/statement", checking)).andExpect(status().isBadRequest());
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
        // newest first across page breaks too
        assertThat(text).containsSubsequence("Deposit number 90", "Deposit number 45", "Deposit number 1 ");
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
