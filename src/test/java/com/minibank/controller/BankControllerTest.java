package com.minibank.controller;

import com.minibank.dto.request.AccountRequest;
import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.request.TransferRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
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
        ClientRequest request = new ClientRequest(
                "Ivan Petrov", "ivan@example.com");

        ClientResponse response = new ClientResponse(
                1L, "Ivan Petrov", "ivan@example.com");

        when(clients.registerClient(request)).thenReturn(response);

        mockMvc.perform(post("/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Ivan Petrov",
                                    "email": "ivan@example.com"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Ivan Petrov"))
                .andExpect(jsonPath("$.email").value("ivan@example.com"));

        verify(clients).registerClient(request);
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
        AccountRequest request = new AccountRequest(1L, "ACC-001");

        AccountResponse response = new AccountResponse(
                1L, 1L, "ACC-001", BigDecimal.ZERO);

        when(accounts.openAccount(request)).thenReturn(response);

        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "clientId": 1,
                                    "accountNumber": "ACC-001"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.clientId").value(1))
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.balance").value(0));

        verify(accounts).openAccount(request);
        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldGetAccount() throws Exception {
        AccountResponse response = new AccountResponse(
                1L, 1L, "ACC-001", new BigDecimal("1000.00"));

        when(accounts.getAccount(1L)).thenReturn(response);

        mockMvc.perform(get("/accounts/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.clientId").value(1))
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
        TransferRequest request = new TransferRequest(
                1L, 2L, new BigDecimal("100.00"));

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

        verify(transfers).transfer(request);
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
        TransferRequest request = new TransferRequest(
                1L, 2L, new BigDecimal("1500.00"));

        doThrow(new InsufficientFundsException(
                "Insufficient funds on account 1"))
                .when(transfers).transfer(request);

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

        verify(transfers).transfer(request);
        verifyNoMoreInteractions(clients, accounts, transfers);
    }

    @Test
    void shouldReturnBadRequestWhenAmountIsInvalid() throws Exception {
        TransferRequest request = new TransferRequest(
                1L, 2L, BigDecimal.ZERO);

        doThrow(new IllegalArgumentException(
                "Amount must be greater than 0"))
                .when(transfers).transfer(request);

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

        verify(transfers).transfer(request);
        verifyNoMoreInteractions(clients, accounts, transfers);
    }
}