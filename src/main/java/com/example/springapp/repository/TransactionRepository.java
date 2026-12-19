package com.example.springapp.repository;

import java.math.BigDecimal;

import com.example.springapp.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /** Paged statement for one account, in the pageable's order. */
    Page<Transaction> findByAccountAccountNumber(String accountNumber, Pageable pageable);

    /** Same, limited to entries whose description contains {@code text}, case ignored (LIKE wildcards in it are escaped). */
    Page<Transaction> findByAccountAccountNumberAndDescriptionContainingIgnoreCase(String accountNumber, String text,
                                                                                  Pageable pageable);

    /** All entries of one account in [from, to), oldest first: the lines of a printed statement. */
    @Query("""
            select t from Transaction t
            where t.account.id = :accountId and t.createdAt >= :from and t.createdAt < :to
            order by t.createdAt asc, t.id asc""")
    List<Transaction> findStatementLines(Long accountId, Instant from, Instant to);

    /**
     * Entries of the given accounts in [from, to), oldest first, with the other side of transfers and its
     * owner loaded: the raw material for the insights page.
     */
    @Query("""
            select t from Transaction t
            left join fetch t.counterparty c left join fetch c.owner
            where t.account.id in :accountIds and t.createdAt >= :from and t.createdAt < :to
            order by t.createdAt asc, t.id asc""")
    List<Transaction> findForInsights(Collection<Long> accountIds, Instant from, Instant to);

    /** The given entries of one account, oldest first; ids of other accounts are simply not found. */
    List<Transaction> findByAccountIdAndIdInOrderByCreatedAtAscIdAsc(Long accountId, Collection<Long> ids);

    /** The last entry before {@code before}; its balanceAfter is the account balance at that moment. */
    Optional<Transaction> findFirstByAccountIdAndCreatedAtBeforeOrderByCreatedAtDescIdDesc(Long accountId, Instant before);

    /**
     * What a customer has sent to other customers since {@code since}, in one currency. Moves between
     * their own accounts do not count.
     */
    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.type = com.example.springapp.model.TransactionType.TRANSFER_OUT
              and t.account.owner.id = :customerId
              and t.account.currency = :currency
              and t.createdAt >= :since
              and t.counterparty.owner.id <> :customerId""")
    BigDecimal sumSentToOthersSince(Long customerId, String currency, Instant since);
}
