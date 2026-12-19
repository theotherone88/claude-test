package com.example.springapp.api.dto;

import com.example.springapp.model.TransferResult;

/**
 * What the sender sees of a transfer: their own ledger entry and where the money went.
 * The recipient's entry stays out of it, because its balanceAfter is the recipient's balance,
 * which the sender must not learn when the target account belongs to another customer.
 */
public record TransferResponse(TransactionResponse outgoing, String toAccountNumber) {

    public static TransferResponse from(TransferResult r) {
        return new TransferResponse(TransactionResponse.from(r.outgoing()),
                r.incoming().getAccount().getAccountNumber());
    }
}
