package com.minibank.service;

import com.minibank.dto.request.AccountRequest;
import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.dto.response.TransactionResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class AccountServiceIntegrationTest {

    private final AccountService accountService;
    private final ClientService clientService;
    private final AccountRepository accounts;
    private final ClientRepository clients;
    private final TransactionRepository transactions;
    private final DataSource dataSource;

    private Long clientId;
    private Long accountId;

    @Autowired
    public AccountServiceIntegrationTest(
            AccountService accountService,
            ClientService clientService,
            AccountRepository accounts,
            ClientRepository clients,
            TransactionRepository transactions,
            DataSource dataSource
    ) {
        this.accountService = accountService;
        this.clientService = clientService;
        this.accounts = accounts;
        this.clients = clients;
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

        ClientResponse response = clientService.registerClient(new ClientRequest("Ivan Petrov", "ivan@example.com"));

        clientId = response.id();
        Client client = clients.findById(clientId).orElseThrow();

        Account account = new Account(client, "ACC-001");
        account.changeBalance(new BigDecimal("1000.00"));

        accountId = accounts.saveAndFlush(account).getId();
    }

    @Test
    void shouldOpenAccountSuccessfully() {
        AccountRequest request = new AccountRequest(clientId, "ACC-002");

        AccountResponse account = accountService.openAccount(request);

        assertThat(account.id()).isNotNull();
        assertThat(account.clientId()).isEqualTo(clientId);
        assertThat(account.accountNumber()).isEqualTo("ACC-002");
        assertThat(account.balance()).isEqualByComparingTo(BigDecimal.ZERO);

        Account savedAccount = accounts.findById(account.id()).orElseThrow();

        assertThat(savedAccount.getAccountNumber()).isEqualTo("ACC-002");
        assertThat(savedAccount.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(accounts.count()).isEqualTo(2);
    }

    @Test
    void shouldRejectOpeningAccountForNonexistentClient() {
        AccountRequest request = new AccountRequest(Long.MAX_VALUE, "ACC-002");

        assertThatThrownBy(() -> accountService.openAccount(request))
                .isInstanceOf(AccountNotFoundException.class);

        assertThat(accounts.count()).isEqualTo(1);
    }

    @Test
    void shouldGetExistingAccount() {
        AccountResponse account = accountService.getAccount(accountId);

        assertThat(account.id()).isEqualTo(accountId);
        assertThat(account.clientId()).isEqualTo(clientId);
        assertThat(account.accountNumber()).isEqualTo("ACC-001");
        assertThat(account.balance()).isEqualByComparingTo("1000.00");
    }

    @Test
    void shouldThrowExceptionWhenAccountDoesNotExist() {
        assertThatThrownBy(() -> accountService.getAccount(Long.MAX_VALUE))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void shouldDebitAccountSuccessfully() {
        accountService.debit(accountId, new BigDecimal("300.00"));

        assertBalance("700.00");
    }

    @Test
    void shouldRejectDebitWhenInsufficientFunds() {
        assertThatThrownBy(() ->
                accountService.debit(accountId, new BigDecimal("1500.00")))
                .isInstanceOf(InsufficientFundsException.class);

        assertBalance("1000.00");
    }

    @Test
    void shouldCreditAccountSuccessfully() {
        accountService.credit(accountId, new BigDecimal("500.00"));

        assertBalance("1500.00");
    }

    @Test
    void shouldGetAccountTransactions() {
        Account account = accounts.findById(accountId).orElseThrow();

        transactions.saveAndFlush(
                new Transaction(
                        account,
                        new BigDecimal("-100.00"),
                        "TRANSFER_OUT"
                )
        );

        transactions.saveAndFlush(
                new Transaction(
                        account,
                        new BigDecimal("200.00"),
                        "TRANSFER_IN"
                )
        );

        List<TransactionResponse> result = accountService.getTransactions(accountId);

        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(TransactionResponse::type)
                .containsExactly("TRANSFER_IN", "TRANSFER_OUT");
    }

    private void assertBalance(String expectedBalance) {
        Account account = accounts.findById(accountId).orElseThrow();

        assertThat(account.getBalance()).isEqualByComparingTo(expectedBalance);
    }
}