package com.example.springapp.api.dto;

import com.example.springapp.model.Account;
import com.example.springapp.model.AccountType;

/** Another customer's account as a transfer target: the owner's name and the account, nothing private. */
public record RecipientResponse(String accountNumber, AccountType type, String currency,
                                String firstName, String lastName) {

    public static RecipientResponse from(Account a) {
        return new RecipientResponse(a.getAccountNumber(), a.getType(), a.getCurrency(),
                a.getOwner().getFirstName(), a.getOwner().getLastName());
    }
}
