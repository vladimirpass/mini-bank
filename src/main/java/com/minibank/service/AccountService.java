package com.minibank.service;

import com.minibank.dto.request.AccountRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.TransactionResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.mapper.BankMapper;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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

    public AccountResponse openAccount(AccountRequest request) {
        if (request.clientId() == null) throw new IllegalArgumentException("clientId is required");
        if (request.accountNumber() == null || request.accountNumber().isBlank()) throw new IllegalArgumentException("accountNumber is required");

        Client client = clients.findById(request.clientId())
                .orElseThrow(() -> new AccountNotFoundException("Client not found: " + request.clientId()));

        Account account = accounts.save(BankMapper.toEntity(request, client));
        return BankMapper.toResponse(account);
    }

    public AccountResponse getAccount(Long accountId) {
        return BankMapper.toResponse(getAccountEntity(accountId));
    }

    private Account getAccountEntity(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));
    }

    public Account debit(Long accountId, BigDecimal amount) {
        validateAmount(amount);
        Account account = getAccountEntity(accountId);
        BigDecimal newBalance = account.getBalance().subtract(amount);

        if (newBalance.signum() < 0) throw new InsufficientFundsException("Insufficient funds on account " + accountId);

        account.changeBalance(newBalance);
        return accounts.saveAndFlush(account);
    }

    public Account credit(Long accountId, BigDecimal amount) {
        validateAmount(amount);

        Account account = getAccountEntity(accountId);
        account.changeBalance(account.getBalance().add(amount));

        return accounts.save(account);
    }

    public List<TransactionResponse> getTransactions(Long accountId) {
        getAccountEntity(accountId);

        return transactions.findByAccountIdOrderByTimestampDescIdDesc(accountId)
                .stream()
                .map(BankMapper::toResponse)
                .toList();
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("Amount must be greater than 0");
    }
}