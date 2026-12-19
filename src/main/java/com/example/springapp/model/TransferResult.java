package com.example.springapp.model;

/** The two ledger entries a transfer creates: the debit on the source and the credit on the target. */
public record TransferResult(Transaction outgoing, Transaction incoming) {
}
