package com.example.springapp.service;

import com.example.springapp.exception.AccountClosedException;
import com.example.springapp.exception.AccountNotFoundException;
import com.example.springapp.exception.ConflictException;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.exception.PayeeNotFoundException;
import com.example.springapp.model.Account;
import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.Customer;
import com.example.springapp.model.Payee;
import com.example.springapp.repository.AccountRepository;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.PayeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/** Saved payees: the accounts a customer sends money to often, under their own nicknames. */
@Service
@Transactional(readOnly = true)
public class PayeeService {

    private final PayeeRepository payees;
    private final AccountRepository accounts;
    private final CustomerRepository customers;

    public PayeeService(PayeeRepository payees, AccountRepository accounts, CustomerRepository customers) {
        this.payees = payees;
        this.accounts = accounts;
        this.customers = customers;
    }

    public List<Payee> list(Long customerId) {
        return payees.findAllForCustomer(customerId);
    }

    /**
     * Saves an open account of another customer under a nickname. Own accounts are refused (the
     * transfer form lists them anyway), and so is saving the same account twice.
     */
    @Transactional
    public Payee add(Long customerId, String accountNumber, String nickname) {
        Customer owner = customers.findById(customerId).orElseThrow(() -> new CustomerNotFoundException(customerId));
        String number = accountNumber.strip();
        Account account = accounts.findByAccountNumber(number).orElseThrow(() -> new AccountNotFoundException(number));
        if (Objects.equals(account.getOwner().getId(), customerId)) {
            throw new IllegalArgumentException("Account " + number + " is one of your own accounts");
        }
        if (account.getStatus() != AccountStatus.OPEN) {
            throw new AccountClosedException(number);
        }
        payees.findByOwnerIdAndAccountId(customerId, account.getId()).ifPresent(existing -> {
            throw new ConflictException("Account " + number + " is already saved as \"" + existing.getNickname() + "\"");
        });
        return payees.save(new Payee(owner, account, nickname.strip()));
    }

    /** Removes one of the customer's payees; someone else's payee is reported as not found. */
    @Transactional
    public void delete(Long customerId, Long payeeId) {
        Payee payee = payees.findByIdAndOwnerId(payeeId, customerId)
                .orElseThrow(() -> new PayeeNotFoundException(payeeId));
        payees.delete(payee);
    }
}
