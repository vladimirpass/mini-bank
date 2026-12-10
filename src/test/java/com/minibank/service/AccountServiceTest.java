package com.minibank.service;

import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accounts;

    @Mock
    private TransactionRepository transactions;

    @Mock
    private ClientRepository clients;

    @InjectMocks
    private AccountService accountService;

    @Test
    void openAccount_shouldThrowException_whenClientNotFound() {
        // Arrange
        Long clientId = 999L;
        when(clients.findById(clientId)).thenReturn(Optional.empty());

        // Act
        AccountNotFoundException exception = assertThrows(
                AccountNotFoundException.class,
                () -> accountService.openAccount(
                        clientId, "ACC-001")
        );

        // Assert
        assertEquals("Client not found: 999", exception.getMessage());

        verify(clients).findById(clientId);
        verifyNoInteractions(accounts, transactions);
        verifyNoMoreInteractions(clients);
    }

    @Test
    void debit_shouldThrowException_whenInsufficientFunds() {
        // Arrange
        Long accountId = 1L;
        Account account = new Account(mock(Client.class), "ACC-001");

        account.changeBalance(new BigDecimal("100.00"));

        when(accounts.findById(accountId)).thenReturn(Optional.of(account));

        // Act
        InsufficientFundsException exception = assertThrows(
                InsufficientFundsException.class,
                () -> accountService.debit(
                        accountId, new BigDecimal("200.00"))
        );

        // Assert
        assertEquals("Insufficient funds on account 1", exception.getMessage());

        assertEquals(new BigDecimal("100.00"), account.getBalance());

        verify(accounts).findById(accountId);
        verifyNoMoreInteractions(accounts);
        verifyNoInteractions(clients, transactions);
    }

    @Test
    void debit_shouldDecreaseBalance_whenSufficientFunds() {
        // Arrange
        Long accountId = 1L;

        Account account = new Account(mock(Client.class), "ACC-001");
        account.changeBalance(new BigDecimal("1000.00"));

        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        when(accounts.saveAndFlush(account)).thenReturn(account);

        // Act
        Account result = accountService.debit(accountId, new BigDecimal("300.00"));

        // Assert
        assertSame(account, result);
        assertEquals(new BigDecimal("700.00"), result.getBalance());

        verify(accounts).findById(accountId);
        verify(accounts).saveAndFlush(account);

        verifyNoMoreInteractions(accounts);
        verifyNoInteractions(clients, transactions);
    }
}
