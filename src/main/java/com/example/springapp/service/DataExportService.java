package com.example.springapp.service;

import com.example.springapp.api.dto.DataExport;
import com.example.springapp.exception.CustomerNotFoundException;
import com.example.springapp.model.Account;
import com.example.springapp.model.Customer;
import com.example.springapp.model.Transaction;
import com.example.springapp.repository.AccountRepository;
import com.example.springapp.repository.CustomerRepository;
import com.example.springapp.repository.DocumentRepository;
import com.example.springapp.repository.CardRepository;
import com.example.springapp.repository.PayeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;

/** Collects all of a customer's data into one export, in a single read-only transaction. */
@Service
@Transactional(readOnly = true)
public class DataExportService {

    private final CustomerRepository customers;
    private final AccountRepository accounts;
    private final PayeeRepository payees;
    private final CardRepository cards;
    private final DocumentRepository documents;

    public DataExportService(CustomerRepository customers, AccountRepository accounts, PayeeRepository payees,
                             CardRepository cards, DocumentRepository documents) {
        this.documents = documents;
        this.customers = customers;
        this.accounts = accounts;
        this.payees = payees;
        this.cards = cards;
    }

    public DataExport export(Long customerId) {
        Customer c = customers.findById(customerId).orElseThrow(() -> new CustomerNotFoundException(customerId));
        var person = new DataExport.Person(c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getRole(),
                c.getStreet(), c.getPostalCode(), c.getCity(), c.getCountry(), c.getOccupation(), c.getCreatedAt());
        var ownAccounts = accounts.findByOwnerId(customerId).stream()
                .sorted(Comparator.comparing(Account::getCreatedAt))
                .map(DataExportService::account)
                .toList();
        var ownCards = cards.findAllForCustomer(customerId).stream()
                .map(k -> new DataExport.ExportedCard(k.getLast4(), k.getAccount().getAccountNumber(),
                        k.getCardholderName(), k.getExpiryMonth(), k.getExpiryYear(), k.getStatus(), k.getIssuedAt(),
                        k.getLostAt()))
                .toList();
        var savedPayees = payees.findAllForCustomer(customerId).stream()
                .map(p -> new DataExport.ExportedPayee(p.getNickname(), p.getAccount().getAccountNumber(), p.getCreatedAt()))
                .toList();
        var ownDocuments = documents.findByOwnerIdOrderByUploadedAtDescIdDesc(customerId).stream()
                .map(d -> new DataExport.ExportedDocument(d.getId(), d.getTitle(), d.getDescription(), d.getCategory(),
                        d.getDocumentDate(), d.getFilename(), d.getContentType(), d.getSize(), d.getUploadedAt()))
                .toList();
        return new DataExport(Instant.now(), person, ownAccounts, ownCards, savedPayees, ownDocuments);
    }

    private static DataExport.ExportedAccount account(Account a) {
        // getTransactions() is ordered oldest first
        var history = a.getTransactions().stream().map(DataExportService::transaction).toList();
        return new DataExport.ExportedAccount(a.getAccountNumber(), a.getType(), a.getCurrency(), a.getStatus(),
                a.getBalance(), a.getCreatedAt(), history);
    }

    private static DataExport.ExportedTransaction transaction(Transaction t) {
        return new DataExport.ExportedTransaction(t.getId(), t.getCreatedAt(), t.getType(), t.getAmount(),
                t.getBalanceAfter(), t.getDescription(),
                t.getCounterparty() == null ? null : t.getCounterparty().getAccountNumber());
    }
}
