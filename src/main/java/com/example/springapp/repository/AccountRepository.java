package com.example.springapp.repository;

import com.example.springapp.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    boolean existsByAccountNumber(String accountNumber);

    List<Account> findByOwnerId(Long customerId);

    /** Just the owner's id, for access checks without loading the account. */
    @Query("select a.owner.id from Account a where a.accountNumber = :accountNumber")
    Optional<Long> findOwnerIdByAccountNumber(String accountNumber);
}
