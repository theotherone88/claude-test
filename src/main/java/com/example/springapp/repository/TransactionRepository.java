package com.example.springapp.repository;

import com.example.springapp.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /** Paged statement for one account, newest first. */
    Page<Transaction> findByAccountAccountNumberOrderByCreatedAtDesc(String accountNumber, Pageable pageable);
}
