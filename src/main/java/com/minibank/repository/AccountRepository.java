package com.minibank.repository;

import com.minibank.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByClientIdOrderById(Long clientId);

    List<Account> findByAccountNumber(String accountNumber);
}
