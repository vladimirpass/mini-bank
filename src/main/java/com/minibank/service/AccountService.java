package com.minibank.service;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.model.Account;
import com.minibank.dto.TransactionResponse;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.minibank.model.Client;

import java.util.List;

@Service
public class AccountService {

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private TransactionRepository transactions;

    @Autowired
    private ClientService clientService;

    public Account openAccount(Long clientId, String accountNumber) {
        if (clientId == null) {
            throw new IllegalArgumentException("clientId is required");
        }
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("accountNumber is required");
        }

        Client client = clientService.getClient(clientId);
        return accounts.save(new Account(client, accountNumber));
    }

    public Account getAccount(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));
    }

    public List<Account> getAccountsForClient(Long clientId) {
        return accounts.findByClientIdOrderById(clientId);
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
