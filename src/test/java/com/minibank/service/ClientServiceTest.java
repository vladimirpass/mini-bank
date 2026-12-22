package com.minibank.service;

import com.minibank.dto.request.ClientRequest;
import com.minibank.dto.response.AccountResponse;
import com.minibank.dto.response.ClientResponse;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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

    @InjectMocks
    private ClientService clientService;

    @Test
    void registerClient_shouldRegisterSuccessfully() {
        ClientRequest request = new ClientRequest("Ivan Petrov", "ivan@example.com");
        Client client = new Client(1L, "Ivan Petrov", "ivan@example.com");

        when(clients.save(any(Client.class))).thenReturn(client);

        ClientResponse result = clientService.registerClient(request);

        assertEquals(1L, result.id());
        assertEquals("Ivan Petrov", result.name());
        assertEquals("ivan@example.com", result.email());

        verify(clients).save(any(Client.class));
        verifyNoMoreInteractions(clients, accounts);
    }

    @Test
    void getAccounts_shouldUseRepositoryInsteadOfAccountService() {
        Long clientId = 1L;

        Client client = new Client(clientId, "Ivan Petrov", "ivan@example.com");
        Account account = new Account(1L, clientId, "ACC-001", BigDecimal.ZERO);

        when(clients.findById(clientId)).thenReturn(Optional.of(client));
        when(accounts.findByClientIdOrderById(clientId)).thenReturn(List.of(account));

        List<AccountResponse> result = clientService.getAccounts(clientId);

        assertEquals(1, result.size());
        assertEquals(account.getId(), result.getFirst().id());
        assertEquals(clientId, result.getFirst().clientId());
        assertEquals("ACC-001", result.getFirst().accountNumber());
        assertEquals(BigDecimal.ZERO, result.getFirst().balance());

        verify(clients).findById(clientId);
        verify(accounts).findByClientIdOrderById(clientId);

        verifyNoMoreInteractions(clients, accounts);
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