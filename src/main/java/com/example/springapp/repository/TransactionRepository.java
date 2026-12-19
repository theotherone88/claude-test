package com.example.springapp.repository;

import com.example.springapp.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /** Paged statement for one account, newest first. */
    Page<Transaction> findByAccountAccountNumberOrderByCreatedAtDesc(String accountNumber, Pageable pageable);

    /** All entries of one account in [from, to), oldest first: the lines of a printed statement. */
    @Query("""
            select t from Transaction t
            where t.account.id = :accountId and t.createdAt >= :from and t.createdAt < :to
            order by t.createdAt asc, t.id asc""")
    List<Transaction> findStatementLines(Long accountId, Instant from, Instant to);

    /** The last entry before {@code before}; its balanceAfter is the account balance at that moment. */
    Optional<Transaction> findFirstByAccountIdAndCreatedAtBeforeOrderByCreatedAtDescIdDesc(Long accountId, Instant before);
}
