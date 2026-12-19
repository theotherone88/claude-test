package com.example.springapp.repository;

import com.example.springapp.model.Payee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PayeeRepository extends JpaRepository<Payee, Long> {

    /** A customer's payees with their accounts loaded, by nickname. */
    @Query("""
            select p from Payee p join fetch p.account
            where p.owner.id = :customerId
            order by lower(p.nickname), p.id""")
    List<Payee> findAllForCustomer(Long customerId);

    Optional<Payee> findByIdAndOwnerId(Long id, Long customerId);

    Optional<Payee> findByOwnerIdAndAccountId(Long customerId, Long accountId);

    @Modifying
    @Query("delete from Payee p where p.owner.id = :customerId")
    void deleteAllForCustomer(Long customerId);
}
