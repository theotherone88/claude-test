package com.example.springapp.service;

import com.example.springapp.exception.CardNotFoundException;
import com.example.springapp.model.Account;
import com.example.springapp.model.AccountType;
import com.example.springapp.model.Card;
import com.example.springapp.repository.CardRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * A customer's debit cards. Every checking account gets one when it is opened; the customer can freeze it,
 * unfreeze it, report it lost and then order a new one. Every method takes the caller's customer id and only
 * finds their own cards, so someone else's card is "not found" rather than "forbidden".
 */
@Service
@Transactional(readOnly = true)
public class CardService {

    private final CardRepository cards;
    private final ZoneId zone;

    public CardService(CardRepository cards, @Value("${bankapp.statement.time-zone:UTC}") ZoneId zone) {
        this.cards = cards;
        this.zone = zone;
    }

    /** Usable cards first (active, then frozen), then lost and cancelled ones; newest first within each. */
    public List<Card> list(Long customerId) {
        return cards.findAllForCustomer(customerId).stream()
                .sorted(Comparator.comparing((Card c) -> c.getStatus().ordinal()))
                .toList();
    }

    /** The card a replacement was ordered for, or null if {@code card} is an original. */
    public Card replaced(Card card) {
        return cards.findByReplacementId(card.getId()).orElse(null);
    }

    @Transactional
    public Card freeze(Long customerId, Long cardId) {
        Card card = get(customerId, cardId);
        card.freeze();
        return card;
    }

    @Transactional
    public Card unfreeze(Long customerId, Long cardId) {
        Card card = get(customerId, cardId);
        card.unfreeze();
        return card;
    }

    @Transactional
    public Card reportLost(Long customerId, Long cardId) {
        Card card = get(customerId, cardId);
        card.reportLost();
        return card;
    }

    /** @return the new card */
    @Transactional
    public Card orderReplacement(Long customerId, Long cardId) {
        Card lost = get(customerId, cardId);
        return cards.save(lost.orderReplacement(YearMonth.now(zone)));
    }

    /** Gives a newly opened checking account its card; other account types get none. */
    @Transactional
    public void issueFor(Account account) {
        if (account.getType() == AccountType.CHECKING) {
            cards.save(Card.issue(account, YearMonth.now(zone)));
        }
    }

    /** Cancels the cards of an account that is being closed. Lost cards stay lost. */
    @Transactional
    public void cancelAllOf(Account account) {
        cards.findByAccountId(account.getId()).forEach(Card::cancel);
    }

    private Card get(Long customerId, Long cardId) {
        return cards.findForCustomer(cardId, customerId).orElseThrow(() -> new CardNotFoundException(cardId));
    }
}
