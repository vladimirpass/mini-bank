package com.minibank.service;

import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;

import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.response.ClientResponse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransferServiceIntegrationTest {

    private final MockMvc mockMvc;
    private final ClientService clientService;
    private final ClientRepository clients;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final DataSource dataSource;

    private Long fromAccountId;
    private Long toAccountId;

    @Autowired
    public TransferServiceIntegrationTest(
            MockMvc mockMvc,
            ClientService clientService,
            ClientRepository clients,
            AccountRepository accounts,
            TransactionRepository transactions,
            DataSource dataSource
    ) {
        this.mockMvc = mockMvc;
        this.clientService = clientService;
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

        ClientResponse response = clientService.registerClient(new ClientRequest("Ivan Petrov", "ivan@example.com"));
        Client client = clients.findById(response.id()).orElseThrow();

        Account from = new Account(client, "ACC-001");
        from.changeBalance(new BigDecimal("1000.00"));

        Account to = new Account(client, "ACC-002");
        to.changeBalance(new BigDecimal("200.00"));

        fromAccountId = accounts.saveAndFlush(from).getId();
        toAccountId = accounts.saveAndFlush(to).getId();
    }

    @Test
    void shouldTransferMoneySuccessfully() throws Exception {
        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fromAccountId": %d,
                                    "toAccountId": %d,
                                    "amount": 300.00
                                }
                                """.formatted(fromAccountId, toAccountId)))
                .andExpect(status().isOk())
                .andExpect(content().string("Transfer completed successfully"));

        assertBalance(fromAccountId, "700.00");
        assertBalance(toAccountId, "500.00");

        assertThat(transactions.count()).isEqualTo(2);
    }

    @Test
    void shouldRejectTransferWhenInsufficientFunds() throws Exception {
        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fromAccountId": %d,
                                    "toAccountId": %d,
                                    "amount": 1500.00
                                }
                                """.formatted(fromAccountId, toAccountId)))
                .andExpect(status().isConflict());

        assertBalance(fromAccountId, "1000.00");
        assertBalance(toAccountId, "200.00");

        assertThat(transactions.count()).isZero();
    }

    @Test
    void shouldRollbackWhenRecipientAccountDoesNotExist() throws Exception {
        Long nonexistentAccountId = Long.MAX_VALUE;

        assertThat(accounts.existsById(nonexistentAccountId)).isFalse();

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fromAccountId": %d,
                                    "toAccountId": %d,
                                    "amount": 300.00
                                }
                                """.formatted(fromAccountId, nonexistentAccountId)))
                .andExpect(status().isNotFound());

        assertBalance(fromAccountId, "1000.00");
        assertBalance(toAccountId, "200.00");

        assertThat(transactions.count()).isZero();
    }

    private void assertBalance(Long accountId, String expectedBalance) {
        Account account = accounts.findById(accountId).orElseThrow();
        assertThat(account.getBalance()).isEqualByComparingTo(new BigDecimal(expectedBalance));
    }
}