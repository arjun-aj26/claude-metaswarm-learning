package com.enterprise.crm.opportunity.repository;

import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import com.enterprise.crm.opportunity.entity.Pipeline;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PipelineRepository extends SoftDeleteRepository<Pipeline> {

    @Query("SELECT p FROM Pipeline p WHERE p.deleted = false AND p.isDefault = true")
    Optional<Pipeline> findDefault();

    boolean existsByNameAndDeletedFalse(String name);
}
