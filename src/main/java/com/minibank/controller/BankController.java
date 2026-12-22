package com.minibank.controller;

import com.minibank.dto.request.AccountRequest;
import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.request.TransferRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.dto.response.TransactionResponse;
import com.minibank.service.AccountService;
import com.minibank.service.ClientService;
import com.minibank.service.TransferService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<ClientResponse> registerClient(@RequestBody ClientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(clients.registerClient(request));
    }

    @GetMapping("/clients/{clientId}/accounts")
    public ResponseEntity<List<AccountResponse>> getClientAccounts(@PathVariable Long clientId) {
        return ResponseEntity.ok(clients.getAccounts(clientId));
    }

    @PostMapping("/accounts")
    public ResponseEntity<AccountResponse> openAccount(@RequestBody AccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accounts.openAccount(request));
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable Long accountId) {
        return ResponseEntity.ok(accounts.getAccount(accountId));
    }

    @GetMapping("/accounts/{accountId}/transactions")
    public ResponseEntity<List<TransactionResponse>> getTransactions(@PathVariable Long accountId) {
        return ResponseEntity.ok(accounts.getTransactions(accountId));
    }

    @PostMapping("/transfer")
    public ResponseEntity<String> transfer(@RequestBody TransferRequest request) {
        transfers.transfer(request);
        return ResponseEntity.ok("Transfer completed successfully");
    }
}