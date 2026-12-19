package com.example.springapp.security;

import com.example.springapp.model.Role;
import com.example.springapp.service.CustomerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin at startup from BANKAPP_ADMIN_EMAIL and BANKAPP_ADMIN_PASSWORD.
 * Nothing happens when they are unset or the admin already exists; an existing password is never reset.
 * There is no default password on purpose.
 */
@Component
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final CustomerService customers;
    private final String email;
    private final String password;

    AdminBootstrap(CustomerService customers,
                   @Value("${bankapp.admin.email:}") String email,
                   @Value("${bankapp.admin.password:}") String password) {
        this.customers = customers;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.info("No admin configured (set BANKAPP_ADMIN_EMAIL and BANKAPP_ADMIN_PASSWORD to create one)");
            return;
        }
        if (customers.emailTaken(email)) {
            log.info("Admin {} already exists", email);
            return;
        }
        customers.create("Bank", "Admin", email, password, Role.ADMIN);
        log.info("Created admin {}", email);
    }
}
