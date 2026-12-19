package com.example.springapp.model;

import com.example.springapp.exception.ConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.YearMonth;

/**
 * A debit card on an account. Only the last four digits are kept: the bank never stores a full card number.
 * Status changes go through the methods here, so a lost or cancelled card can never become usable again.
 */
@Entity
@Table(name = "cards")
public class Card {

    /** How long a new card is valid, counted from the month it is issued. */
    static final int VALID_YEARS = 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private Account account;

    @Column(nullable = false, length = 4, updatable = false)
    private String last4;

    @Column(nullable = false, length = 100, updatable = false)
    private String cardholderName;

    /** Last month the card can be used, as on the card. */
    @Column(nullable = false, updatable = false)
    private int expiryMonth;

    @Column(nullable = false, updatable = false)
    private int expiryYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CardStatus status = CardStatus.ACTIVE;

    @Column(nullable = false, updatable = false)
    private Instant issuedAt;

    private Instant lostAt;

    /** The card ordered in place of this one after it was lost; null until then. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replacement_id", unique = true)
    private Card replacement;

    protected Card() {
        // required by JPA
    }

    private Card(Account account, String cardholderName, YearMonth issued) {
        this.account = account;
        this.cardholderName = cardholderName;
        this.last4 = String.format("%04d", RANDOM.nextInt(10_000));
        YearMonth expiry = issued.plusYears(VALID_YEARS);
        this.expiryMonth = expiry.getMonthValue();
        this.expiryYear = expiry.getYear();
    }

    /** A new active card on {@code account}, in its owner's name, valid {@value #VALID_YEARS} years from {@code issued}. */
    public static Card issue(Account account, YearMonth issued) {
        Customer owner = account.getOwner();
        return new Card(account, owner.getFirstName() + " " + owner.getLastName(), issued);
    }

    @PrePersist
    void onCreate() {
        if (issuedAt == null) issuedAt = Instant.now();
    }

    public void freeze() {
        if (status != CardStatus.ACTIVE) throw conflict("frozen");
        status = CardStatus.FROZEN;
    }

    public void unfreeze() {
        if (status != CardStatus.FROZEN) throw conflict("unfrozen");
        status = CardStatus.ACTIVE;
    }

    /** Blocks the card for good. Works whether it is active or frozen. */
    public void reportLost() {
        if (!isUsable()) throw conflict("reported lost");
        status = CardStatus.LOST;
        lostAt = Instant.now();
    }

    /** Orders a new card in place of this lost one: once per lost card, and only while the account is open. */
    public Card orderReplacement(YearMonth issued) {
        if (!canOrderReplacement()) {
            throw new ConflictException(status != CardStatus.LOST ? "Only a lost card can be replaced"
                    : replacement != null ? "A new card has already been ordered for this one"
                    : "The account of this card is closed");
        }
        replacement = issue(account, issued);
        return replacement;
    }

    public boolean canOrderReplacement() {
        return status == CardStatus.LOST && replacement == null && account.isOpen();
    }

    /** Called when the account is closed: a card that could still be used is cancelled. */
    public void cancel() {
        if (isUsable()) status = CardStatus.CANCELLED;
    }

    public boolean isUsable() {
        return status == CardStatus.ACTIVE || status == CardStatus.FROZEN;
    }

    private ConflictException conflict(String action) {
        return new ConflictException("A card that is " + status.name().toLowerCase() + " cannot be " + action);
    }

    public Long getId() { return id; }
    public Account getAccount() { return account; }
    public String getLast4() { return last4; }
    public String getCardholderName() { return cardholderName; }
    public int getExpiryMonth() { return expiryMonth; }
    public int getExpiryYear() { return expiryYear; }
    public CardStatus getStatus() { return status; }
    public Instant getIssuedAt() { return issuedAt; }
    public Instant getLostAt() { return lostAt; }
    public Card getReplacement() { return replacement; }
}
