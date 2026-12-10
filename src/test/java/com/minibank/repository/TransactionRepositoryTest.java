package com.minibank.repository;

import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TransactionRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final ClientRepository clientRepository;
    private final TestEntityManager entityManager;

    private Account account;
    private Account anotherAccount;

    @Autowired
    TransactionRepositoryTest(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            ClientRepository clientRepository,
            TestEntityManager entityManager
    ) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.clientRepository = clientRepository;
        this.entityManager = entityManager;
    }

    @BeforeEach
    void setUp() {
        Client client = clientRepository.saveAndFlush(
                new Client(null, "Ivan Petrov", "ivan@test.com")
        );

        account = accountRepository.saveAndFlush(
                new Account(client, "ACC-001")
        );

        anotherAccount = accountRepository.saveAndFlush(
                new Account(client, "ACC-002")
        );
    }

    @Test
    void shouldSaveTransaction() {
        Transaction transaction = transactionRepository.saveAndFlush(
                new Transaction(
                        account,
                        new BigDecimal("100.00"),
                        "TRANSFER_IN"
                )
        );

        assertThat(transaction.getId()).isNotNull();

        entityManager.clear();

        Transaction found = transactionRepository
                .findById(transaction.getId())
                .orElseThrow();

        assertThat(found.getAccountId()).isEqualTo(account.getId());
        assertThat(found.getAmount()).isEqualByComparingTo("100.00");
        assertThat(found.getType()).isEqualTo("TRANSFER_IN");
        assertThat(found.getTimestamp()).isNotNull();
    }

    @Test
    void shouldReturnEmptyWhenTransactionDoesNotExist() {
        assertThat(transactionRepository.findById(Long.MAX_VALUE))
                .isEmpty();
    }

    @Test
    void shouldFindTransactionsOnlyForRequestedAccount() {
        Transaction first = transactionRepository.saveAndFlush(
                new Transaction(
                        account,
                        new BigDecimal("100.00"),
                        "TRANSFER_IN"
                )
        );

        transactionRepository.saveAndFlush(
                new Transaction(
                        anotherAccount,
                        new BigDecimal("200.00"),
                        "TRANSFER_IN"
                )
        );

        entityManager.clear();

        List<Transaction> transactions = transactionRepository
                .findByAccountIdOrderByTimestampDescIdDesc(
                        account.getId()
                );

        assertThat(transactions)
                .extracting(Transaction::getId)
                .containsExactly(first.getId());
    }

    @Test
    void shouldReturnEmptyWhenAccountHasNoTransactions() {
        assertThat(
                transactionRepository
                        .findByAccountIdOrderByTimestampDescIdDesc(
                                account.getId()
                        )
        ).isEmpty();
    }

    @Test
    void shouldOrderTransactionsByTimestampDescending() {
        LocalDateTime timestamp =
                LocalDateTime.of(2026, 1, 1, 12, 0);

        Transaction newest = transactionRepository.saveAndFlush(
                new Transaction(
                        null,
                        account.getId(),
                        new BigDecimal("300.00"),
                        "TRANSFER_IN",
                        timestamp.plusDays(2)
                )
        );

        Transaction oldest = transactionRepository.saveAndFlush(
                new Transaction(
                        null,
                        account.getId(),
                        new BigDecimal("100.00"),
                        "TRANSFER_IN",
                        timestamp
                )
        );

        Transaction middle = transactionRepository.saveAndFlush(
                new Transaction(
                        null,
                        account.getId(),
                        new BigDecimal("200.00"),
                        "TRANSFER_IN",
                        timestamp.plusDays(1)
                )
        );

        entityManager.clear();

        List<Transaction> transactions = transactionRepository
                .findByAccountIdOrderByTimestampDescIdDesc(
                        account.getId()
                );

        assertThat(transactions)
                .extracting(Transaction::getId)
                .containsExactly(
                        newest.getId(),
                        middle.getId(),
                        oldest.getId()
                );
    }

    @Test
    void shouldOrderTransactionsByIdWhenTimestampsAreEqual() {
        LocalDateTime timestamp =
                LocalDateTime.of(2026, 1, 1, 12, 0);

        Transaction first = transactionRepository.saveAndFlush(
                new Transaction(
                        null,
                        account.getId(),
                        new BigDecimal("100.00"),
                        "TRANSFER_IN",
                        timestamp
                )
        );

        Transaction second = transactionRepository.saveAndFlush(
                new Transaction(
                        null,
                        account.getId(),
                        new BigDecimal("200.00"),
                        "TRANSFER_IN",
                        timestamp
                )
        );

        entityManager.clear();

        List<Transaction> transactions = transactionRepository
                .findByAccountIdOrderByTimestampDescIdDesc(
                        account.getId()
                );

        assertThat(transactions)
                .extracting(Transaction::getId)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void shouldSaveNegativeAmountForOutgoingTransfer() {
        Transaction transaction = transactionRepository.saveAndFlush(
                new Transaction(
                        account,
                        new BigDecimal("-150.00"),
                        "TRANSFER_OUT"
                )
        );

        entityManager.clear();

        Transaction found = transactionRepository
                .findById(transaction.getId())
                .orElseThrow();

        assertThat(found.getAmount())
                .isEqualByComparingTo("-150.00");

        assertThat(found.getType())
                .isEqualTo("TRANSFER_OUT");
    }
}