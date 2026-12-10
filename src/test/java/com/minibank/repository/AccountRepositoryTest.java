package com.minibank.repository;

import com.minibank.model.Account;
import com.minibank.model.Client;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class AccountRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private final AccountRepository accountRepository;
    private final ClientRepository clientRepository;
    private final TestEntityManager entityManager;

    private Client client;

    @Autowired
    AccountRepositoryTest(
            AccountRepository accountRepository,
            ClientRepository clientRepository,
            TestEntityManager entityManager
    ) {
        this.accountRepository = accountRepository;
        this.clientRepository = clientRepository;
        this.entityManager = entityManager;
    }

    @BeforeEach
    void setUp() {
        client = clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );
    }

    @Test
    void shouldSaveAccount() {
        Account account = new Account(client, "ACC-001");

        Account saved = accountRepository.saveAndFlush(account);

        assertThat(saved.getId()).isNotNull();

        entityManager.clear();

        Account found = accountRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(found.getClientId()).isEqualTo(client.getId());
        assertThat(found.getAccountNumber()).isEqualTo("ACC-001");
        assertThat(found.getBalance()).isEqualByComparingTo("0.00");
    }

    @Test
    void shouldReturnEmptyWhenAccountDoesNotExist() {
        assertThat(accountRepository.findById(Long.MAX_VALUE))
                .isEmpty();
    }

    @Test
    void shouldFindAccountByAccountNumber() {
        accountRepository.saveAndFlush(
                new Account(client, "ACC-002")
        );

        entityManager.clear();

        List<Account> accounts =
                accountRepository.findByAccountNumber("ACC-002");

        assertThat(accounts)
                .hasSize(1);

        assertThat(accounts.getFirst().getAccountNumber())
                .isEqualTo("ACC-002");
    }

    @Test
    void shouldReturnEmptyWhenAccountNumberDoesNotExist() {
        assertThat(
                accountRepository.findByAccountNumber("UNKNOWN")
        ).isEmpty();
    }

    @Test
    void shouldFindClientAccountsOrderedById() {
        Account first = accountRepository.saveAndFlush(
                new Account(client, "ACC-003")
        );

        Account second = accountRepository.saveAndFlush(
                new Account(client, "ACC-004")
        );

        Client anotherClient = clientRepository.saveAndFlush(
                new Client(null, "Petr Ivanov", "petr@test.com")
        );

        accountRepository.saveAndFlush(
                new Account(anotherClient, "ACC-005")
        );

        entityManager.clear();

        List<Account> accounts =
                accountRepository.findByClientIdOrderById(
                        client.getId()
                );

        assertThat(accounts)
                .extracting(Account::getId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    void shouldReturnEmptyWhenClientHasNoAccounts() {
        assertThat(
                accountRepository.findByClientIdOrderById(client.getId())
        ).isEmpty();
    }

    @Test
    void shouldUpdateAccountBalance() {
        Account account = accountRepository.saveAndFlush(
                new Account(client, "ACC-006")
        );

        account.changeBalance(new BigDecimal("1500.50"));

        accountRepository.saveAndFlush(account);

        entityManager.clear();

        Account updated = accountRepository.findById(account.getId())
                .orElseThrow();

        assertThat(updated.getBalance())
                .isEqualByComparingTo("1500.50");
    }
}
