package com.example.springapp.model;

public enum CardStatus {
    /** Can be used. */
    ACTIVE,
    /** Blocked for now by the customer; unfreezing makes it usable again. */
    FROZEN,
    /** Reported lost: blocked for good. The customer may order one replacement. */
    LOST,
    /** Blocked for good because its account was closed. */
    CANCELLED
}
