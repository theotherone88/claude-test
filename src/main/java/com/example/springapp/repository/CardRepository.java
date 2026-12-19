package com.example.springapp.repository;

import com.example.springapp.model.Card;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {

    /** A customer's cards with their accounts, newest first. */
    @Query("""
            select c from Card c join fetch c.account a
            where a.owner.id = :customerId
            order by c.issuedAt desc, c.id desc""")
    List<Card> findAllForCustomer(Long customerId);

    /** One card, only if {@code customerId} owns it. */
    @Query("select c from Card c join fetch c.account a where c.id = :id and a.owner.id = :customerId")
    Optional<Card> findForCustomer(Long id, Long customerId);

    /** The card this one replaced, if any. */
    Optional<Card> findByReplacementId(Long replacementId);

    List<Card> findByAccountId(Long accountId);
}
