package com.enterprise.crm.lead.repository;

import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import com.enterprise.crm.lead.entity.Lead;
import com.enterprise.crm.lead.entity.Lead.LeadStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LeadRepository extends SoftDeleteRepository<Lead> {

    @Query("SELECT l FROM Lead l WHERE l.deleted = false AND l.status = :status")
    Page<Lead> findByStatus(LeadStatus status, Pageable pageable);

    @Query("SELECT l FROM Lead l WHERE l.deleted = false AND l.ownerUserId = :ownerId")
    Page<Lead> findByOwner(UUID ownerId, Pageable pageable);

    @Query("SELECT l FROM Lead l WHERE l.deleted = false AND l.converted = false ORDER BY l.score DESC")
    Page<Lead> findUnconvertedByScoreDesc(Pageable pageable);

    Optional<Lead> findByEmailHashAndDeletedFalse(String emailHash);

    boolean existsByEmailHashAndDeletedFalse(String emailHash);

    long countByStatusAndDeletedFalse(LeadStatus status);

    long countByConvertedTrueAndDeletedFalse();

    @Query("SELECT AVG(l.score) FROM Lead l WHERE l.deleted = false AND l.converted = false")
    Double avgScoreOfActiveLeads();
}
