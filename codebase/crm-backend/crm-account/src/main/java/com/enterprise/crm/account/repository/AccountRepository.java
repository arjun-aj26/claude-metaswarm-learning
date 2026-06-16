package com.enterprise.crm.account.repository;

import com.enterprise.crm.account.entity.Account;
import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountRepository extends SoftDeleteRepository<Account> {

    @Query("SELECT a FROM Account a WHERE a.deleted = false AND a.ownerUserId = :ownerId")
    Page<Account> findByOwner(UUID ownerId, Pageable pageable);

    @Query("SELECT a FROM Account a WHERE a.deleted = false AND a.teamId = :teamId")
    Page<Account> findByTeam(UUID teamId, Pageable pageable);

    @Query("SELECT a FROM Account a WHERE a.deleted = false AND LOWER(a.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    Page<Account> searchByName(String name, Pageable pageable);

    boolean existsByNameAndDeletedFalse(String name);

    Optional<Account> findByAccountNumberAndDeletedFalse(String accountNumber);

    long countByDeletedFalse();
}
