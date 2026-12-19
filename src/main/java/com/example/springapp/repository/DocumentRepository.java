package com.example.springapp.repository;

import com.example.springapp.model.CustomerDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<CustomerDocument, Long> {

    /** Newest upload first. Only the details: the files stay unloaded. */
    List<CustomerDocument> findByOwnerIdOrderByUploadedAtDescIdDesc(Long customerId);

    Optional<CustomerDocument> findByIdAndOwnerId(Long id, Long customerId);

    long countByOwnerId(Long customerId);
}
