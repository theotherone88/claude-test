package com.example.springapp.api;

import com.example.springapp.api.dto.CustomerResponse;
import com.example.springapp.api.dto.EmailChangeRequest;
import com.example.springapp.api.dto.LoginRequest;
import com.example.springapp.api.dto.PasswordChangeRequest;
import com.example.springapp.api.dto.RegisterRequest;
import com.example.springapp.model.Customer;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.security.AppUser;
import com.example.springapp.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Registration and session login for the frontend. Logout is POST /api/auth/logout,
 * handled by Spring Security (see SecurityConfig): it ends the session and answers 204.
 */
@RestController
@Tag(name = "auth", description = "Register, log in and out. Log in here first: Swagger UI then sends the session cookie.")
public class AuthController {

    private final CustomerService customerService;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final SecurityContextRepository contexts;
    private final AccessGuard access;

    public AuthController(CustomerService customerService,
                          AuthenticationManager authenticationManager,
                          SessionAuthenticationStrategy sessionStrategy,
                          SecurityContextRepository contexts,
                          AccessGuard access) {
        this.customerService = customerService;
        this.authenticationManager = authenticationManager;
        this.sessionStrategy = sessionStrategy;
        this.contexts = contexts;
        this.access = access;
    }

    @Operation(summary = "Sign up as a new customer", description = "Does not log in; call /api/auth/login next.")
    @ApiResponse(responseCode = "201", description = "Registered")
    @ApiResponse(responseCode = "409", description = "Email already registered")
    @PostMapping("/api/auth/register")
    public ResponseEntity<CustomerResponse> register(@Valid @RequestBody RegisterRequest req) {
        Customer customer = customerService.register(req.firstName(), req.lastName(), req.email(), req.password());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/customers/{id}").buildAndExpand(customer.getId()).toUri();
        return ResponseEntity.created(location).body(CustomerResponse.from(customer));
    }

    @Operation(summary = "Log in", description = """
            Starts a session (HttpOnly JSESSIONID cookie) and issues a new XSRF-TOKEN cookie.
            Send that cookie's value as the X-XSRF-TOKEN header on every POST, PUT and DELETE.""")
    @ApiResponse(responseCode = "200", description = "Logged in; the body is the current user")
    @ApiResponse(responseCode = "401", description = "Wrong email or password")
    @PostMapping("/api/auth/login")
    public CustomerResponse login(@Valid @RequestBody LoginRequest req,
                                  HttpServletRequest request, HttpServletResponse response) {
        Authentication checked = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(req.email(), req.password()));
        AppUser user = ((AppUser) checked.getPrincipal()).withoutPassword();
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());

        // new session id and new CSRF token, so nothing issued before login stays valid
        sessionStrategy.onAuthentication(auth, request, response);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken csrf) {
            csrf.getToken(); // writes the new XSRF-TOKEN cookie into this response
        }

        return CustomerResponse.from(customerService.getCustomer(user.customerId()));
    }

    @Operation(summary = "Change your password", description = "Needs the current password. Other sessions stay logged in.")
    @ApiResponse(responseCode = "204", description = "Changed")
    @ApiResponse(responseCode = "400", description = "Current password wrong, or the new one too short or unchanged")
    @PutMapping("/api/me/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest req) {
        customerService.changePassword(access.currentUser().customerId(), req.currentPassword(), req.newPassword());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Change your login email", description = "Needs the current password. Log in with the new email from then on.")
    @ApiResponse(responseCode = "200", description = "Changed; the body is the updated user")
    @ApiResponse(responseCode = "400", description = "Current password wrong, or the email invalid or unchanged")
    @ApiResponse(responseCode = "409", description = "Email already used by another customer")
    @PutMapping("/api/me/email")
    public CustomerResponse changeEmail(@Valid @RequestBody EmailChangeRequest req,
                                        HttpServletRequest request, HttpServletResponse response) {
        Customer customer = customerService.changeEmail(access.currentUser().customerId(), req.currentPassword(), req.email());
        // the session still names the old email: put the updated user into it
        AppUser user = AppUser.of(customer).withoutPassword();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return CustomerResponse.from(customer);
    }

    @Operation(summary = "The logged-in user", description = "401 when not logged in: handy for the frontend's start-up check.")
    @GetMapping("/api/me")
    public CustomerResponse me() {
        return CustomerResponse.from(customerService.getCustomer(access.currentUser().customerId()));
    }
}
