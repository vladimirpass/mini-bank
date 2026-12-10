package com.minibank.repository;

import com.minibank.model.Account;
import com.minibank.model.Client;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class ClientRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private final ClientRepository clientRepository;
    private final AccountRepository accountRepository;
    private final TestEntityManager entityManager;

    @Autowired
    ClientRepositoryTest(
            ClientRepository clientRepository,
            AccountRepository accountRepository,
            TestEntityManager entityManager
    ) {
        this.clientRepository = clientRepository;
        this.accountRepository = accountRepository;
        this.entityManager = entityManager;
    }

    @Test
    void shouldSaveClient() {
        Client client = clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );

        assertThat(client.getId()).isNotNull();

        entityManager.clear();

        Client found = clientRepository.findById(client.getId())
                .orElseThrow();

        assertThat(found.getName()).isEqualTo("Ivan Petrov");
        assertThat(found.getEmail()).isEqualTo("ivan@test.com");
    }

    @Test
    void shouldReturnEmptyWhenClientDoesNotExist() {
        assertThat(clientRepository.findById(Long.MAX_VALUE))
                .isEmpty();
    }

    @Test
    void shouldReturnTrueWhenEmailExists() {
        clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );

        entityManager.clear();

        assertThat(clientRepository.existsByEmail("ivan@test.com"))
                .isTrue();
    }

    @Test
    void shouldReturnFalseWhenEmailDoesNotExist() {
        assertThat(clientRepository.existsByEmail("unknown@test.com"))
                .isFalse();
    }

    @Test
    void shouldRejectDuplicateEmail() {
        clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );

        assertThatThrownBy(() ->
                clientRepository.saveAndFlush(
                        new Client(null, "Petr Ivanov", "ivan@test.com")
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldFindAllClientsWithAccounts() {
        Client first = clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );

        Client second = clientRepository.saveAndFlush(
                new Client(null, "Petr Ivanov", "petr@test.com")
        );

        accountRepository.saveAndFlush(
                new Account(first, "ACC-001")
        );

        accountRepository.saveAndFlush(
                new Account(first, "ACC-002")
        );

        accountRepository.saveAndFlush(
                new Account(second, "ACC-003")
        );

        entityManager.clear();

        List<Client> clients = clientRepository.findAllWithAccounts();

        assertThat(clients)
                .extracting(Client::getId)
                .containsExactly(first.getId(), second.getId());

        assertThat(Hibernate.isInitialized(
                clients.get(0).getAccounts()
        )).isTrue();

        assertThat(Hibernate.isInitialized(
                clients.get(1).getAccounts()
        )).isTrue();

        assertThat(clients.get(0).getAccounts())
                .extracting(Account::getAccountNumber)
                .containsExactlyInAnyOrder("ACC-001", "ACC-002");

        assertThat(clients.get(1).getAccounts())
                .extracting(Account::getAccountNumber)
                .containsExactly("ACC-003");
    }

    @Test
    void shouldFindClientWithoutAccounts() {
        Client client = clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );

        entityManager.clear();

        List<Client> clients = clientRepository.findAllWithAccounts();

        assertThat(clients).hasSize(1);

        Client found = clients.getFirst();

        assertThat(found.getId()).isEqualTo(client.getId());

        assertThat(Hibernate.isInitialized(found.getAccounts()))
                .isTrue();

        assertThat(found.getAccounts()).isEmpty();
    }
}