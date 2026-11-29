package com.minibank.service;


import com.minibank.dto.TransactionResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final ClientRepository clients;

    public AccountService(AccountRepository accounts, TransactionRepository transactions, ClientRepository clients) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.clients = clients;
    }

    public Account openAccount(Long clientId, String accountNumber) {
        if (clientId == null) throw new IllegalArgumentException("clientId is required");
        if (accountNumber == null || accountNumber.isBlank()) throw new IllegalArgumentException("accountNumber is required");

        Client client = clients.findById(clientId)
                .orElseThrow(() -> new AccountNotFoundException("Client not found: " + clientId));

        return accounts.save(new Account(client, accountNumber));
    }

    public Account getAccount(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));
    }

    public List<TransactionResponse> getTransactions(Long accountId) {
        getAccount(accountId);

        return transactions.findByAccountIdOrderByTimestampDescIdDesc(accountId).stream()
                .map(tx -> new TransactionResponse(
                        tx.getId(),
                        tx.getAccountId(),
                        tx.getAmount(),
                        tx.getType(),
                        tx.getTimestamp()
                ))
                .toList();
    }
}