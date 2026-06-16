package com.enterprise.crm.account.repository;

import com.enterprise.crm.account.entity.Contact;
import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ContactRepository extends SoftDeleteRepository<Contact> {

    Page<Contact> findByAccountIdAndDeletedFalse(UUID accountId, Pageable pageable);

    Optional<Contact> findByEmailHashAndDeletedFalse(String emailHash);

    boolean existsByEmailHashAndDeletedFalse(String emailHash);

    @Query("SELECT c FROM Contact c WHERE c.deleted = false AND c.ownerUserId = :ownerId")
    Page<Contact> findByOwner(UUID ownerId, Pageable pageable);

    @Query("SELECT c FROM Contact c WHERE c.deleted = false " +
           "AND LOWER(CONCAT(c.firstName, ' ', c.lastName)) LIKE LOWER(CONCAT('%', :name, '%'))")
    Page<Contact> searchByName(String name, Pageable pageable);

    long countByAccountIdAndDeletedFalse(UUID accountId);
}
