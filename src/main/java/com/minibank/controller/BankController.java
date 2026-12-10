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
import org.springframework.http.ResponseEntity;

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
    public ResponseEntity<Client> registerClient(@RequestBody ClientRequest request) {
        return ResponseEntity.ok(clients.registerClient(request.name(),request.email()));
    }

    @GetMapping("/clients/{clientId}/accounts")
    public ResponseEntity<List<Account>> getClientAccounts(@PathVariable Long clientId) {
        return ResponseEntity.ok(clients.getAccounts(clientId));
    }

    @PostMapping("/accounts")
    public ResponseEntity<Account> openAccount(@RequestBody AccountRequest request){
        return ResponseEntity.ok(accounts.openAccount(request.clientId(), request.accountNumber()));
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<Account> getAccount(@PathVariable Long accountId) {
        return ResponseEntity.ok(accounts.getAccount(accountId));
    }

    @GetMapping("/accounts/{accountId}/transactions")
    public ResponseEntity<List<TransactionResponse>> getTransactions(@PathVariable Long accountId) {
        return ResponseEntity.ok(accounts.getTransactions(accountId));
    }

    @PostMapping("/transfer")
    public ResponseEntity<String> transfer(@RequestBody TransferRequest request) {
        transfers.transfer(request.fromAccountId(), request.toAccountId(), request.amount());
        return ResponseEntity.ok("Transfer completed successfully");
    }
}