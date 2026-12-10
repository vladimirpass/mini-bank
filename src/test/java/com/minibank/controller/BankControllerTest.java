package com.minibank.controller;

import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.service.AccountService;
import com.minibank.service.ClientService;
import com.minibank.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BankController.class)
class BankControllerTest {

    private final MockMvc mockMvc;

    @MockitoBean
    private ClientService clients;

    @MockitoBean
    private AccountService accounts;

    @MockitoBean
    private TransferService transfers;

    @Autowired
    public BankControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void shouldRegisterClient() throws Exception {
        Client client = mock(Client.class);

        when(client.getName()).thenReturn("Ivan Petrov");
        when(client.getEmail()).thenReturn("ivan@example.com");

        when(clients.registerClient(
                "Ivan Petrov", "ivan@example.com"))
                .thenReturn(client);

        mockMvc.perform(post("/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Ivan Petrov",
                                    "email": "ivan@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ivan Petrov"))
                .andExpect(jsonPath("$.email").value("ivan@example.com"));

        verify(clients).registerClient(
                "Ivan Petrov", "ivan@example.com");

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldGetClientAccounts() throws Exception {
        when(clients.getAccounts(1L)).thenReturn(List.of());

        mockMvc.perform(get("/clients/1/accounts"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(clients).getAccounts(1L);

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldOpenAccount() throws Exception {
        Account account = mock(Account.class);

        when(account.getId()).thenReturn(1L);
        when(account.getAccountNumber()).thenReturn("ACC-001");
        when(account.getBalance()).thenReturn(BigDecimal.ZERO);

        when(accounts.openAccount(1L, "ACC-001"))
                .thenReturn(account);

        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "clientId": 1,
                                    "accountNumber": "ACC-001"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.balance").value(0));

        verify(accounts).openAccount(1L, "ACC-001");

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldGetAccount() throws Exception {
        Account account = mock(Account.class);

        when(account.getId()).thenReturn(1L);
        when(account.getAccountNumber()).thenReturn("ACC-001");
        when(account.getBalance())
                .thenReturn(new BigDecimal("1000.00"));

        when(accounts.getAccount(1L)).thenReturn(account);

        mockMvc.perform(get("/accounts/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.balance").value(1000));

        verify(accounts).getAccount(1L);

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldGetTransactions() throws Exception {
        when(accounts.getTransactions(1L)).thenReturn(List.of());

        mockMvc.perform(get("/accounts/1/transactions"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(accounts).getTransactions(1L);

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldTransferMoney() throws Exception {
        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fromAccountId": 1,
                                    "toAccountId": 2,
                                    "amount": 100.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        "Transfer completed successfully"));

        verify(transfers).transfer(
                1L, 2L, new BigDecimal("100.00"));

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {
        when(accounts.getAccount(999L))
                .thenThrow(new AccountNotFoundException(
                        "Account not found: 999"));

        mockMvc.perform(get("/accounts/999"))
                .andExpect(status().isNotFound());

        verify(accounts).getAccount(999L);

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldReturnConflictWhenInsufficientFunds() throws Exception {
        doThrow(new InsufficientFundsException(
                "Insufficient funds on account 1"))
                .when(transfers)
                .transfer(1L, 2L, new BigDecimal("1500.00"));

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fromAccountId": 1,
                                    "toAccountId": 2,
                                    "amount": 1500.00
                                }
                                """))
                .andExpect(status().isConflict());

        verify(transfers).transfer(1L, 2L, new BigDecimal("1500.00"));

        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldReturnBadRequestWhenAmountIsInvalid() throws Exception {
        doThrow(new IllegalArgumentException(
                "Amount must be greater than 0"))
                .when(transfers)
                .transfer(1L, 2L, BigDecimal.ZERO);

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fromAccountId": 1,
                                    "toAccountId": 2,
                                    "amount": 0
                                }
                                """))
                .andExpect(status().isBadRequest());

        verify(transfers).transfer(1L, 2L, BigDecimal.ZERO);

        verifyNoMoreInteractions(clients, accounts, transfers);
    }
}
