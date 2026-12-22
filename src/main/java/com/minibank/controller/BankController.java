package com.minibank.controller;

import com.minibank.dto.AccountRequest;
import com.minibank.dto.ClientRequest;
import com.minibank.dto.TransactionResponse;
import com.minibank.dto.TransferRequest;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.service.AccountService;
import com.minibank.service.ClientService;
import com.minibank.service.TransferService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class BankController {

    private final ClientService clients;
    private final AccountService accounts;
    private final TransferService transfers;

    public BankController(ClientService clients, AccountService accounts, TransferService transfers) {
        this.clients = clients;
        this.accounts = accounts;
        this.transfers = transfers;
    }

    @PostMapping("/clients")
    public Client registerClient(@RequestBody ClientRequest request) {
        return clients.registerClient(request.name(), request.email());
    }

    @GetMapping("/clients/{clientId}/accounts")
    public List<Account> getClientAccounts(@PathVariable Long clientId) {
        return clients.getAccounts(clientId);
    }

    @PostMapping("/accounts")
    public Account openAccount(@RequestBody AccountRequest request) {
        return accounts.openAccount(request.clientId(), request.accountNumber());
    }

    @GetMapping("/accounts/{accountId}")
    public Account getAccount(@PathVariable Long accountId) {
        return accounts.getAccount(accountId);
    }

    @GetMapping("/accounts/{accountId}/transactions")
    public List<TransactionResponse> getTransactions(@PathVariable Long accountId) {
        return accounts.getTransactions(accountId);
    }

    @PostMapping("/transfers")
    public String transfer(@RequestBody TransferRequest request) {
        transfers.transfer(request.fromAccountId(), request.toAccountId(), request.amount());
        return "Transfer completed successfully";
    }
}