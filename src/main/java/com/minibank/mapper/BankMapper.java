package com.minibank.mapper;

import com.minibank.dto.request.AccountRequest;
import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.dto.response.TransactionResponse;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;

public final class BankMapper {

    private BankMapper() {}

    public static Client toEntity(ClientRequest request) {
        return new Client(
                null,
                request.name(),
                request.email()
        );
    }

    public static Account toEntity(AccountRequest request, Client client) {
        return new Account(
                client,
                request.accountNumber()
        );
    }

    public static ClientResponse toResponse(Client client) {
        return new ClientResponse(
                client.getId(),
                client.getName(),
                client.getEmail()
        );
    }

    public static AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getClientId(),
                account.getAccountNumber(),
                account.getBalance()
        );
    }

    public static TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAccountId(),
                transaction.getAmount(),
                transaction.getType(),
                transaction.getTimestamp()
        );
    }
}