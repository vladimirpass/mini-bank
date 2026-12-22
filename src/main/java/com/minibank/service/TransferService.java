package com.minibank.service;

import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Transaction;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class TransferService {

    private final AccountRepository accounts;
    private final TransactionRepository transactions;

    public TransferService(AccountRepository accounts, TransactionRepository transactions) {
        this.accounts = accounts;
        this.transactions = transactions;
    }

    @Transactional
    public void transfer(Long fromAccountId, Long toAccountId, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("Amount must be greater than 0");
        if (fromAccountId == null || toAccountId == null) throw new IllegalArgumentException("Both account IDs are required");

        Account from = getAccount(fromAccountId);
        BigDecimal balance = from.getBalance().subtract(amount);

        if (balance.signum() < 0) throw new InsufficientFundsException("Insufficient funds on account " + fromAccountId);

        from.changeBalance(balance);
        accounts.saveAndFlush(from);
        transactions.saveAndFlush(new Transaction(from, amount.negate(), "TRANSFER_OUT"));

        Account to = getAccount(toAccountId);
        to.changeBalance(to.getBalance().add(amount));
        accounts.save(to);
        transactions.save(new Transaction(to, amount, "TRANSFER_IN"));
    }

    private Account getAccount(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));
    }
}