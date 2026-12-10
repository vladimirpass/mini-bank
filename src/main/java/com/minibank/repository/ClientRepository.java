package com.minibank.repository;

import com.minibank.model.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClientRepository extends JpaRepository<Client, Long> {

    boolean existsByEmail(String email);

    @Query("select c from Client c left join fetch c.accounts order by c.id")
    List<Client> findAllWithAccounts();
}
