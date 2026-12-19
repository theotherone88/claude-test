package com.example.springapp.demo;

import com.example.springapp.model.Account;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.Customer;
import com.example.springapp.model.CustomerProfile;
import com.example.springapp.model.Role;
import com.example.springapp.model.Transaction;
import com.example.springapp.model.TransferResult;
import com.example.springapp.service.AccountService;
import com.example.springapp.service.CustomerService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Fills an empty database with demo customers who can log in, their accounts and about three
 * months of history, so the API, Swagger UI and PDF statements have something to show.
 * <p>
 * Every booking goes through the normal service methods in date order, so balances and ledger
 * entries are exactly what the app itself would produce; afterwards only the timestamps are moved
 * into the past. Runs once: if the demo customers already exist it does nothing.
 * <p>
 * Turn it off with {@code bankapp.demo-data.enabled=false} (env BANKAPP_DEMO_DATA=false) anywhere the
 * database is not throw-away: the demo logins below are public.
 */
@Component
@ConditionalOnProperty(name = "bankapp.demo-data.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    /** Shared password of every demo login. */
    public static final String PASSWORD = "pass";
    public static final String WALDI = "waldi@bank.demo";
    public static final String JONAS = "jonas@bank.demo";
    public static final String LENA = "lena@bank.demo";
    public static final String ADMIN = "admin@bank.demo";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final int HISTORY_DAYS = 92;

    private final CustomerService customers;
    private final AccountService accounts;

    @PersistenceContext
    private EntityManager em;

    public DemoDataSeeder(CustomerService customers, AccountService accounts) {
        this.customers = customers;
        this.accounts = accounts;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (customers.emailTaken(WALDI)) {
            log.info("Demo data already present, nothing to seed");
            return;
        }
        LocalDate start = LocalDate.now(ZoneOffset.UTC).minusDays(HISTORY_DAYS);
        new Script(start).play();
        log.info("Demo data loaded: logins {}, {}, {} (customers) and {} (admin), password '{}'",
                WALDI, JONAS, LENA, ADMIN, PASSWORD);
    }

    /** Builds the timeline for all customers, then books it in chronological order. */
    private final class Script {

        private final LocalDate start;
        private final Random random = new Random(42); // same "random" amounts on every start
        private final List<Event> events = new ArrayList<>();

        Script(LocalDate start) {
            this.start = start;
        }

        void play() {
            Customer maria = customer("Maria", "Schneider", WALDI, Role.CUSTOMER,
                    new CustomerProfile("Lindenstraße 12", "10969", "Berlin", "Germany", "Street Cleaner"));
            Customer jonas = customer("Jonas", "Weber", JONAS, Role.CUSTOMER,
                    new CustomerProfile("Oranienstraße 41", "10999", "Berlin", "Germany", "Graphic designer"));
            Customer lena = customer("Lena", "Fischer", LENA, Role.CUSTOMER,
                    new CustomerProfile(null, null, "Potsdam", "Germany", "Student"));
            customer("Bank", "Admin", ADMIN, Role.ADMIN, CustomerProfile.EMPTY);

            String mariaChecking = account(maria, AccountType.CHECKING);
            String mariaSavings = account(maria, AccountType.SAVINGS);
            String jonasChecking = account(jonas, AccountType.CHECKING);
            String lenaChecking = account(lena, AccountType.CHECKING);
            String lenaSavings = account(lena, AccountType.SAVINGS);
            String lenaOld = account(lena, AccountType.SAVINGS);

            // ---- Maria: salaried, pays rent, saves every month ----
            deposit(0, 9, mariaChecking, "2500.00", "Opening deposit");
            deposit(0, 10, mariaSavings, "2000.00", "Transfer from previous bank");
            for (int m = 0; m < 3; m++) {
                int d = m * 30;
                deposit(d + 1, 7, mariaChecking, "3250.00", "Salary - Acme GmbH");
                withdraw(d + 2, 8, mariaChecking, "1150.00", "Rent - Hausverwaltung Berlin");
                transfer(d + 3, 9, mariaChecking, mariaSavings, "500.00", "Monthly savings plan");
                withdraw(d + 5, 6, mariaChecking, "59.99", "Electricity - Stadtwerke");
                withdraw(d + 6, 6, mariaChecking, "39.99", "Mobile & internet");
                withdraw(d + 15, 6, mariaChecking, "12.99", "Streaming subscription");
                for (int week : new int[]{4, 11, 18, 25}) {
                    withdraw(d + week, hour(), mariaChecking, amount(35, 120),
                            week % 2 == 0 ? "Supermarket - REWE" : "Supermarket - Edeka");
                }
                withdraw(d + 9, hour(), mariaChecking, amount(25, 90), pick("Restaurant - La Piazza", "Cafe Einstein", "Sushi Circle"));
                withdraw(d + 21, hour(), mariaChecking, amount(20, 150), pick("Online shop", "Bookshop - Dussmann", "Pharmacy"));
            }
            transfer(40, 19, mariaChecking, jonasChecking, "45.50", "Concert tickets");
            withdraw(55, 14, mariaSavings, "300.00", "Holiday deposit");

            // ---- Jonas: smaller salary, pays Maria back for dinner ----
            deposit(0, 11, jonasChecking, "800.00", "Opening deposit");
            for (int m = 0; m < 3; m++) {
                int d = m * 30;
                deposit(d + 1, 8, jonasChecking, "2800.00", "Salary - Nordlicht Media");
                withdraw(d + 3, 9, jonasChecking, "890.00", "Rent - WG Kreuzberg");
                withdraw(d + 12, 6, jonasChecking, "29.90", "Gym membership");
                withdraw(d + 8, hour(), jonasChecking, amount(30, 95), "Supermarket - Lidl");
                withdraw(d + 22, hour(), jonasChecking, amount(30, 95), "Supermarket - Lidl");
                withdraw(d + 17, hour(), jonasChecking, amount(15, 60), pick("Bar - Klunkerkranich", "Cinema", "Bike repair"));
            }
            transfer(70, 21, jonasChecking, mariaChecking, "32.00", "Dinner split");

            // ---- Lena: student, saves a little, closed an old account ----
            deposit(2, 10, lenaChecking, "1200.00", "Opening deposit");
            deposit(3, 12, lenaOld, "50.00", "Test deposit");
            withdraw(10, 12, lenaOld, "50.00", "Moving money out before closing");
            close(10, 13, lenaOld);
            for (int m = 0; m < 3; m++) {
                int d = m * 30;
                deposit(d + 1, 9, lenaChecking, "934.00", "Scholarship");
                withdraw(d + 5, 10, lenaChecking, "450.00", "Rent - Student housing");
                transfer(d + 6, 11, lenaChecking, lenaSavings, "100.00", "Savings");
                withdraw(d + 13, hour(), lenaChecking, amount(20, 70), "Supermarket - Aldi");
                withdraw(d + 27, hour(), lenaChecking, amount(20, 70), "Supermarket - Aldi");
                withdraw(d + 19, hour(), lenaChecking, "9.99", "Music subscription");
            }

            events.stream()
                    .sorted(Comparator.comparing(Event::at))
                    .forEach(this::book);
        }

        // ---- set-up (dated before the first booking) ----

        private Customer customer(String first, String last, String email, Role role, CustomerProfile profile) {
            Customer c = customers.create(first, last, email, PASSWORD, role);
            c.setProfile(profile); // made-up addresses
            em.flush();
            backdate("customers", c.getId(), start.minusDays(1).atTime(9, 0));
            return c;
        }

        private String account(Customer owner, AccountType type) {
            Account a = accounts.openAccount(owner.getId(), type, "EUR");
            em.flush();
            backdate("accounts", a.getId(), start.atTime(8, 0));
            return a.getAccountNumber();
        }

        // ---- timeline ----

        private void deposit(int day, int hour, String account, String amount, String text) {
            schedule(day, hour, () -> List.of(accounts.deposit(account, new BigDecimal(amount), text)));
        }

        private void withdraw(int day, int hour, String account, String amount, String text) {
            schedule(day, hour, () -> List.of(accounts.withdraw(account, new BigDecimal(amount), text)));
        }

        private void transfer(int day, int hour, String from, String to, String amount, String text) {
            schedule(day, hour, () -> {
                TransferResult r = accounts.transfer(from, to, new BigDecimal(amount), text);
                return List.of(r.outgoing(), r.incoming());
            });
        }

        private void close(int day, int hour, String account) {
            schedule(day, hour, () -> {
                accounts.closeAccount(account);
                return List.of();
            });
        }

        private void schedule(int day, int hour, Booking booking) {
            // the minute keeps bookings on the same day and hour in the order they were written
            events.add(new Event(start.plusDays(day).atTime(hour, events.size() % 60), booking));
        }

        private void book(Event event) {
            List<Transaction> booked = event.booking().run();
            em.flush(); // assigns ids
            for (Transaction t : booked) {
                backdate("transactions", t.getId(), event.at());
            }
        }

        private void backdate(String table, Long id, LocalDateTime at) {
            // created_at is not updatable through JPA on purpose; the seeder is the one exception
            em.createNativeQuery("update " + table + " set created_at = ?1 where id = ?2")
                    .setParameter(1, at.toInstant(ZoneOffset.UTC))
                    .setParameter(2, id)
                    .executeUpdate();
        }

        // ---- deterministic variety ----

        private String amount(int min, int max) {
            double value = min + random.nextDouble() * (max - min);
            return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
        }

        private int hour() {
            return 10 + random.nextInt(10);
        }

        private String pick(String... options) {
            return options[random.nextInt(options.length)];
        }
    }

    private record Event(LocalDateTime at, Booking booking) {
    }

    @FunctionalInterface
    private interface Booking {
        List<Transaction> run();
    }
}
