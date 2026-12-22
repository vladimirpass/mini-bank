package com.minibank.service;

import com.minibank.config.MiniBankProperties;
import com.minibank.dto.request.TransferRequest;
import com.minibank.model.Account;
import com.minibank.model.Transaction;
import com.minibank.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final AccountService accountService;
    private final TransactionRepository transactions;
    private final MiniBankProperties properties;

    public TransferService(AccountService accountService, TransactionRepository transactions, MiniBankProperties properties) {
        this.accountService = accountService;
        this.transactions = transactions;
        this.properties = properties;
    }

    @Transactional
    public void transfer(TransferRequest request) {
        validateTransferRequest(request);

        Account from = accountService.debit(request.fromAccountId(), request.amount());
        transactions.saveAndFlush(new Transaction(from, request.amount().negate(), "TRANSFER_OUT"));

        Account to = accountService.credit(request.toAccountId(), request.amount());
        transactions.save(new Transaction(to, request.amount(), "TRANSFER_IN"));

        logIfLargeTransfer(request.amount());
    }

    private void validateTransferRequest(TransferRequest request) {
        if (request.amount() == null || request.amount().signum() <= 0) throw new IllegalArgumentException("Amount must be greater than 0");
        if (request.fromAccountId() == null || request.toAccountId() == null) throw new IllegalArgumentException("Both account IDs are required");
    }

    private void logIfLargeTransfer(BigDecimal amount) {
        BigDecimal threshold = properties.largeTransferThreshold();
        if (amount.compareTo(threshold) >= 0) log.info("Large transfer: amount={}, threshold={}", amount, threshold);
    }
}