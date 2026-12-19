package com.example.springapp.repository;

import com.example.springapp.model.Account;
import com.example.springapp.model.AccountStatus;
import com.example.springapp.model.Role;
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

    /** Open accounts of other customers (not admins), with their owners, sorted by owner name: transfer recipients. */
    @Query("""
            select a from Account a join fetch a.owner o
            where a.status = :status and o.role = :role and o.id <> :customerId
            order by o.lastName, o.firstName, a.type, a.accountNumber""")
    List<Account> findRecipientAccounts(Long customerId, AccountStatus status, Role role);
}
