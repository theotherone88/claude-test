package com.example.springapp.api.dto;

import com.example.springapp.model.TransferResult;

public record TransferResponse(TransactionResponse outgoing, TransactionResponse incoming) {

    public static TransferResponse from(TransferResult r) {
        return new TransferResponse(TransactionResponse.from(r.outgoing()), TransactionResponse.from(r.incoming()));
    }
}
