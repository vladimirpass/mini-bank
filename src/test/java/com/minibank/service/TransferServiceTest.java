package com.minibank.service;

import com.minibank.config.MiniBankProperties;
import com.minibank.dto.request.TransferRequest;
import com.minibank.event.TransactionEvent;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class TransferServiceTest {

    @Mock
    private AccountService accountService;

    @Mock
    private TransactionRepository transactions;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private TransferService transferService;

    @BeforeEach
    void setUp() {
        MiniBankProperties properties =
                new MiniBankProperties(new BigDecimal("500.00"));

        transferService = new TransferService(
                accountService, transactions, properties, eventPublisher);
    }

    @Test
    void transfer_shouldCompleteSuccessfully() {
        // Arrange
        Long fromId = 1L;
        Long toId = 2L;
        BigDecimal amount = new BigDecimal("100.00");

        TransferRequest request = new TransferRequest(fromId, toId, amount);
        Client client = mock(Client.class);

        Account from = new Account(client, "ACC-001");
        Account to = new Account(client, "ACC-002");

        when(accountService.debit(fromId, amount)).thenReturn(from);
        when(accountService.credit(toId, amount)).thenReturn(to);

        // Act
        transferService.transfer(request);

        // Assert
        verify(accountService).debit(fromId, amount);
        verify(accountService).credit(toId, amount);

        ArgumentCaptor<Transaction> outgoing = ArgumentCaptor.forClass(Transaction.class);
        ArgumentCaptor<Transaction> incoming = ArgumentCaptor.forClass(Transaction.class);
        ArgumentCaptor<TransactionEvent> eventCaptor = ArgumentCaptor.forClass(TransactionEvent.class);

        verify(transactions).saveAndFlush(outgoing.capture());
        verify(transactions).save(incoming.capture());
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        assertEquals(amount.negate(), outgoing.getValue().getAmount());
        assertEquals("TRANSFER_OUT", outgoing.getValue().getType());
        assertEquals(amount, incoming.getValue().getAmount());
        assertEquals("TRANSFER_IN", incoming.getValue().getType());

        TransactionEvent event = eventCaptor.getValue();

        assertNotNull(event.eventId());
        assertNotNull(event.timestamp());
        assertEquals(fromId, event.fromAccountId());
        assertEquals(toId, event.toAccountId());
        assertEquals(amount, event.amount());

        verifyNoMoreInteractions(accountService, transactions, eventPublisher);
    }

    @Test
    void transfer_shouldThrowException_whenInsufficientFunds() {
        // Arrange
        Long fromId = 1L;
        Long toId = 2L;
        BigDecimal amount = new BigDecimal("1000.00");

        TransferRequest request = new TransferRequest(fromId, toId, amount);

        when(accountService.debit(fromId, amount))
                .thenThrow(new InsufficientFundsException("Insufficient funds on account 1"));

        // Act
        assertThrows(InsufficientFundsException.class, () -> transferService.transfer(request));

        // Assert
        verify(accountService).debit(fromId, amount);
        verify(accountService, never()).credit(anyLong(), any(BigDecimal.class));

        verifyNoInteractions(transactions, eventPublisher);
        verifyNoMoreInteractions(accountService);
    }

    @Test
    void transfer_shouldThrowException_whenRecipientNotFound() {
        // Arrange
        Long fromId = 1L;
        Long toId = 999L;
        BigDecimal amount = new BigDecimal("100.00");

        TransferRequest request = new TransferRequest(fromId, toId, amount);
        Account from = new Account(mock(Client.class), "ACC-001");

        when(accountService.debit(fromId, amount)).thenReturn(from);
        when(accountService.credit(toId, amount)).thenThrow(new AccountNotFoundException("Account not found: 999"));

        // Act
        assertThrows(AccountNotFoundException.class, () -> transferService.transfer(request));

        // Assert
        verify(accountService).debit(fromId, amount);
        verify(accountService).credit(toId, amount);

        verify(transactions).saveAndFlush(any(Transaction.class));
        verify(transactions, never()).save(any(Transaction.class));
        verifyNoInteractions(eventPublisher);
        verifyNoMoreInteractions(accountService, transactions);
    }

    @Test
    void transfer_shouldLogLargeTransfer_whenAboveThreshold(CapturedOutput output) {
        // Arrange
        Long fromId = 1L;
        Long toId = 2L;
        BigDecimal amount = new BigDecimal("700.00");

        TransferRequest request = new TransferRequest(fromId, toId, amount);
        Client client = mock(Client.class);

        Account from = new Account(client, "ACC-001");
        Account to = new Account(client, "ACC-002");

        when(accountService.debit(fromId, amount)).thenReturn(from);
        when(accountService.credit(toId, amount)).thenReturn(to);

        // Act
        transferService.transfer(request);

        // Assert
        assertTrue(output.getAll().contains("Large transfer: amount=700.00, threshold=500.00"));

        verify(accountService).debit(fromId, amount);
        verify(accountService).credit(toId, amount);

        verify(transactions).saveAndFlush(any(Transaction.class));
        verify(transactions).save(any(Transaction.class));

        verify(eventPublisher).publishEvent(any(TransactionEvent.class));
        verifyNoMoreInteractions(accountService, transactions, eventPublisher);
    }
}