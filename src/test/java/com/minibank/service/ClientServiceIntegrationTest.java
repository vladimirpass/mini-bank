package com.minibank.service;

import com.minibank.dto.request.AccountRequest;
import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class ClientServiceIntegrationTest {

    private final ClientService clientService;
    private final AccountService accountService;
    private final ClientRepository clients;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final DataSource dataSource;

    @Autowired
    public ClientServiceIntegrationTest(
            ClientService clientService,
            AccountService accountService,
            ClientRepository clients,
            AccountRepository accounts,
            TransactionRepository transactions,
            DataSource dataSource
    ) {
        this.clientService = clientService;
        this.accountService = accountService;
        this.clients = clients;
        this.accounts = accounts;
        this.transactions = transactions;
        this.dataSource = dataSource;
    }

    @BeforeEach
    void setUp() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL()).startsWith("jdbc:h2:mem:");
        }

        transactions.deleteAll();
        accounts.deleteAll();
        clients.deleteAll();
    }

    @Test
    void shouldRegisterClientSuccessfully() {
        ClientRequest request = new ClientRequest("Ivan Petrov", "ivan@example.com");
        ClientResponse client = clientService.registerClient(request);

        assertThat(client.id()).isNotNull();
        assertThat(client.name()).isEqualTo(request.name());
        assertThat(client.email()).isEqualTo(request.email());

        Client savedClient = clients.findById(client.id()).orElseThrow();

        assertThat(savedClient.getName()).isEqualTo("Ivan Petrov");
        assertThat(savedClient.getEmail()).isEqualTo("ivan@example.com");
        assertThat(clients.count()).isEqualTo(1);
    }

    @Test
    void shouldRejectDuplicateEmail() {
        clientService.registerClient(new ClientRequest("Ivan Petrov", "ivan@example.com"));

        assertThatThrownBy(() ->
                clientService.registerClient(new ClientRequest("Petr Ivanov", "ivan@example.com")))
                .isInstanceOfAny(
                        DataIntegrityViolationException.class,
                        IllegalArgumentException.class
                );

        assertThat(clients.count()).isEqualTo(1);
    }

    @Test
    void shouldGetClientAccounts() {
        ClientResponse client = clientService.registerClient(new ClientRequest("Ivan Petrov", "ivan@example.com"));

        AccountResponse firstAccount = accountService.openAccount(new AccountRequest(client.id(), "ACC-001"));
        AccountResponse secondAccount = accountService.openAccount(new AccountRequest(client.id(), "ACC-002"));
        List<AccountResponse> result = clientService.getAccounts(client.id());

        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(AccountResponse::id)
                .containsExactly(
                        firstAccount.id(),
                        secondAccount.id()
                );
    }

    @Test
    void shouldReturnEmptyListWhenClientHasNoAccounts() {
        ClientResponse client = clientService.registerClient(new ClientRequest("Ivan Petrov", "ivan@example.com"));
        List<AccountResponse> result = clientService.getAccounts(client.id());

        assertThat(result).isEmpty();
    }

    @Test
    void shouldThrowExceptionWhenClientDoesNotExist() {
        assertThatThrownBy(() -> clientService.getAccounts(Long.MAX_VALUE))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void shouldReturnOnlyAccountsBelongingToRequestedClient() {
        ClientResponse firstClient = clientService.registerClient(new ClientRequest("Ivan Petrov", "ivan@example.com"));
        ClientResponse secondClient = clientService.registerClient(new ClientRequest("Petr Ivanov", "petr@example.com"));

        AccountResponse firstAccount = accountService.openAccount(new AccountRequest(firstClient.id(), "ACC-001"));
        AccountResponse secondAccount = accountService.openAccount(new AccountRequest(firstClient.id(), "ACC-002"));
        AccountResponse otherClientAccount = accountService.openAccount(new AccountRequest(secondClient.id(), "ACC-003"));

        List<AccountResponse> result = clientService.getAccounts(firstClient.id());

        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(AccountResponse::id)
                .containsExactly(
                        firstAccount.id(),
                        secondAccount.id()
                )
                .doesNotContain(otherClientAccount.id());
    }
}