package com.minibank.service;

import com.minibank.exception.AccountNotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ClientService {

    private final ClientRepository clients;
    private final AccountRepository accounts;

    public ClientService(ClientRepository clients, AccountRepository accounts) {
        this.clients = clients;
        this.accounts = accounts;
    }

    public Client registerClient(String name, String email) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        if (email == null || email.isBlank()) throw new IllegalArgumentException("email is required");

        return clients.save(new Client(null, name, email));
    }

    public Client getClient(Long clientId) {
        return clients.findById(clientId)
                .orElseThrow(() -> new AccountNotFoundException("Client not found: " + clientId));
    }

    public List<Account> getAccounts(Long clientId) {
        getClient(clientId);
        return accounts.findByClientIdOrderById(clientId);
    }
}