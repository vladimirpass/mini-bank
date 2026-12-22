package com.minibank.service;

import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.mapper.BankMapper;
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

    public ClientResponse registerClient(ClientRequest request) {
        if (request.name() == null || request.name().isBlank()) throw new IllegalArgumentException("name is required");
        if (request.email() == null || request.email().isBlank()) throw new IllegalArgumentException("email is required");

        Client client = clients.save(BankMapper.toEntity(request));
        return BankMapper.toResponse(client);
    }

    public Client getClient(Long clientId) {
        return clients.findById(clientId)
                .orElseThrow(() -> new AccountNotFoundException("Client not found: " + clientId));
    }

    public List<AccountResponse> getAccounts(Long clientId) {
        getClient(clientId);

        return accounts.findByClientIdOrderById(clientId)
                .stream()
                .map(BankMapper::toResponse)
                .toList();
    }
}