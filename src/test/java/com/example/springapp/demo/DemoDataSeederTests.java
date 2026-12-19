package com.example.springapp.demo;

import com.example.springapp.model.Account;
import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.Customer;
import com.example.springapp.model.Role;
import com.example.springapp.model.Transaction;
import com.example.springapp.model.TransactionType;
import com.example.springapp.repository.AccountRepository;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.TransactionRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "bankapp.demo-data.enabled=true")
class DemoDataSeederTests {

    @Autowired WebApplicationContext context;
    @Autowired DemoDataSeeder seeder;
    @Autowired CustomerRepository customers;
    @Autowired AccountRepository accounts;
    @Autowired TransactionRepository transactions;

    @Test
    void demoUsersCanLogInAndSeeTheirAccounts() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Customer maria = customers.findByEmail(DemoDataSeeder.MARIA).orElseThrow();

        MockHttpSession session = login(mvc, DemoDataSeeder.MARIA);
        mvc.perform(get("/api/customers/{id}/accounts", maria.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        MockHttpSession admin = login(mvc, DemoDataSeeder.ADMIN);
        mvc.perform(get("/api/me").session(admin)).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/api/customers").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    @Transactional
    void everyLedgerAddsUpEntryByEntry() {
        List<Account> all = accounts.findAll();
        assertThat(all).hasSize(6);
        for (Account account : all) {
            List<Transaction> ledger = account.getTransactions().stream()
                    .sorted(Comparator.comparing(Transaction::getCreatedAt).thenComparing(Transaction::getId))
                    .toList();
            assertThat(ledger).as(account.getAccountNumber()).isNotEmpty();
            BigDecimal balance = BigDecimal.ZERO;
            for (Transaction t : ledger) {
                boolean credit = t.getType() == TransactionType.DEPOSIT || t.getType() == TransactionType.TRANSFER_IN;
                balance = credit ? balance.add(t.getAmount()) : balance.subtract(t.getAmount());
                assertThat(t.getBalanceAfter()).as("%s at %s", t.getDescription(), t.getCreatedAt())
                        .isEqualByComparingTo(balance);
            }
            assertThat(account.getBalance()).isEqualByComparingTo(balance);
        }
    }

    @Test
    @Transactional
    void historyCoversAboutThreeMonthsInThePast() {
        List<Transaction> all = transactions.findAll();
        Instant oldest = all.stream().map(Transaction::getCreatedAt).min(Comparator.naturalOrder()).orElseThrow();
        Instant newest = all.stream().map(Transaction::getCreatedAt).max(Comparator.naturalOrder()).orElseThrow();

        assertThat(Duration.between(oldest, Instant.now()).toDays()).isBetween(85L, 93L);
        assertThat(newest).isBefore(Instant.now());
        assertThat(all.size()).isGreaterThan(80);
        // everyone was created before their first booking, so default statements include it all
        customers.findAll().forEach(c -> assertThat(c.getCreatedAt()).isBefore(oldest));
        accounts.findAll().forEach(a -> assertThat(a.getCreatedAt()).isBefore(oldest));
    }

    @Test
    @Transactional
    void includesAClosedAccountAndOneAdmin() {
        Customer lena = customers.findByEmail(DemoDataSeeder.LENA).orElseThrow();
        assertThat(accounts.findByOwnerId(lena.getId()))
                .extracting(Account::getStatus)
                .containsExactlyInAnyOrder(AccountStatus.OPEN, AccountStatus.OPEN, AccountStatus.CLOSED);
        assertThat(customers.findAll()).filteredOn(c -> c.getRole() == Role.ADMIN).hasSize(1);
    }

    @Test
    void runningAgainAddsNothing() throws Exception {
        long before = transactions.count();
        seeder.run(null);
        assertThat(customers.count()).isEqualTo(4);
        assertThat(transactions.count()).isEqualTo(before);
    }

    @Test
    void mariasStatementShowsTheWholeHistory() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Customer maria = customers.findByEmail(DemoDataSeeder.MARIA).orElseThrow();
        byte[] pdf = mvc.perform(get("/api/customers/{id}/statement", maria.getId())
                        .session(login(mvc, DemoDataSeeder.MARIA)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text.split("Salary - Acme GmbH", -1)).hasSize(4); // three salaries
            assertThat(text).contains("Opening deposit", "Concert tickets", "Dinner split");
            assertThat(doc.getNumberOfPages()).isGreaterThan(1);
        }
    }

    private static MockHttpSession login(MockMvc mvc, String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}""".formatted(email, DemoDataSeeder.PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }
}
