package com.minibank.service;

import com.minibank.exception.AccountNotFoundException;
import com.minibank.model.Account;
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
            assertThat(connection.getMetaData().getURL())
                    .startsWith("jdbc:h2:mem:");
        }
        transactions.deleteAll();
        accounts.deleteAll();
        clients.deleteAll();
    }

    @Test
    void shouldRegisterClientSuccessfully() {
        Client client = clientService.registerClient("Ivan Petrov", "ivan@example.com");

        assertThat(client.getId()).isNotNull();

        Client savedClient = clients.findById(client.getId()).orElseThrow();

        assertThat(savedClient.getName()).isEqualTo("Ivan Petrov");
        assertThat(savedClient.getEmail()).isEqualTo("ivan@example.com");
        assertThat(clients.count()).isEqualTo(1);
    }

    @Test
    void shouldRejectDuplicateEmail() {
        clientService.registerClient("Ivan Petrov", "ivan@example.com");

        assertThatThrownBy(() ->
                clientService.registerClient(
                        "Petr Ivanov",
                        "ivan@example.com"
                ))
                .isInstanceOfAny(DataIntegrityViolationException.class, IllegalArgumentException.class);

        assertThat(clients.count()).isEqualTo(1);
    }

    @Test
    void shouldGetClientAccounts() {
        Client client = clientService.registerClient("Ivan Petrov", "ivan@example.com");

        Account firstAccount = accountService.openAccount(client.getId(), "ACC-001");
        Account secondAccount = accountService.openAccount(client.getId(), "ACC-002");
        List<Account> result = clientService.getAccounts(client.getId());

        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(Account::getId)
                .containsExactly(
                        firstAccount.getId(),
                        secondAccount.getId()
                );
    }

    @Test
    void shouldReturnEmptyListWhenClientHasNoAccounts() {
        Client client = clientService.registerClient("Ivan Petrov", "ivan@example.com");
        List<Account> result = clientService.getAccounts(client.getId());

        assertThat(result).isEmpty();
    }

    @Test
    void shouldThrowExceptionWhenClientDoesNotExist() {
        assertThatThrownBy(() -> clientService.getAccounts(Long.MAX_VALUE)).isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void shouldReturnOnlyAccountsBelongingToRequestedClient() {
        Client firstClient = clientService.registerClient("Ivan Petrov", "ivan@example.com");
        Client secondClient = clientService.registerClient("Petr Ivanov", "petr@example.com");

        Account firstAccount = accountService.openAccount(firstClient.getId(), "ACC-001");
        Account secondAccount = accountService.openAccount(firstClient.getId(), "ACC-002");
        Account otherClientAccount = accountService.openAccount(secondClient.getId(), "ACC-003");

        List<Account> result = clientService.getAccounts(firstClient.getId());

        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(Account::getId)
                .containsExactly(
                        firstAccount.getId(),
                        secondAccount.getId()
                )
                .doesNotContain(otherClientAccount.getId());
    }
}
