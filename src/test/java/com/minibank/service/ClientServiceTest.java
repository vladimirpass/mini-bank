package com.minibank.service;

import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

    @Mock
    private ClientRepository clients;

    @Mock
    private AccountRepository accounts;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private ClientService clientService;

    @Test
    void getAccounts_shouldUseRepositoryInsteadOfAccountService() {
        // Arrange
        Long clientId = 1L;

        Client client = mock(Client.class);
        Account account = new Account(client, "ACC-001");

        when(clients.findById(clientId)).thenReturn(Optional.of(client));

        when(accounts.findByClientIdOrderById(clientId)).thenReturn(List.of(account));

        // Act
        List<Account> result = clientService.getAccounts(clientId);

        // Assert
        assertEquals(1, result.size());
        assertSame(account, result.getFirst());

        verify(clients).findById(clientId);
        verify(accounts).findByClientIdOrderById(clientId);

        verifyNoMoreInteractions(clients, accounts, accountService);
    }

    @Test
    void clientService_shouldNotDependOnAccountService() {

        for (var field : ClientService.class.getDeclaredFields()) {
            assertNotEquals(AccountService.class, field.getType());
        }

        for (var constructor : ClientService.class.getDeclaredConstructors()) {
            for (Class<?> parameter : constructor.getParameterTypes()) {
                assertNotEquals(AccountService.class, parameter);
            }
        }
    }
}