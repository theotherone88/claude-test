package com.example.springapp.api.dto;

import com.example.springapp.model.AccountType;
import com.example.springapp.model.Card;
import com.example.springapp.model.CardStatus;

import java.time.Instant;

/**
 * A card as the customer sees it. There is no full card number: the bank keeps only the last four digits.
 *
 * @param canOrderReplacement true for a lost card whose account is open and that has no replacement yet
 * @param replacesLast4       for a card ordered after a loss, the last digits of the lost one; otherwise null
 */
public record CardResponse(Long id, String last4, String cardholderName, int expiryMonth, int expiryYear,
                           CardStatus status, String accountNumber, AccountType accountType, Instant issuedAt,
                           Instant lostAt, boolean canOrderReplacement, String replacesLast4) {

    public static CardResponse from(Card c, Card replaced) {
        return new CardResponse(c.getId(), c.getLast4(), c.getCardholderName(), c.getExpiryMonth(), c.getExpiryYear(),
                c.getStatus(), c.getAccount().getAccountNumber(), c.getAccount().getType(), c.getIssuedAt(),
                c.getLostAt(), c.canOrderReplacement(), replaced == null ? null : replaced.getLast4());
    }
}
