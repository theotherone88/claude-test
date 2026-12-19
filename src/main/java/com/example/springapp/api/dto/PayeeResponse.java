package com.example.springapp.api.dto;

import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.Payee;

/**
 * A saved payee. Only what the customer entered plus what a transfer needs (currency, whether the
 * account is still open); not the account owner's name, so account numbers cannot be used to look up people.
 */
public record PayeeResponse(Long id, String nickname, String accountNumber, String currency, boolean open) {

    public static PayeeResponse from(Payee p) {
        return new PayeeResponse(p.getId(), p.getNickname(), p.getAccount().getAccountNumber(),
                p.getAccount().getCurrency(), p.getAccount().getStatus() == AccountStatus.OPEN);
    }
}
