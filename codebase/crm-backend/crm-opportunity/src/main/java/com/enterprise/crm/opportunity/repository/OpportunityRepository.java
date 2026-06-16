package com.enterprise.crm.opportunity.repository;

import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import com.enterprise.crm.opportunity.entity.Opportunity;
import com.enterprise.crm.opportunity.entity.Opportunity.ForecastCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.UUID;

@Repository
public interface OpportunityRepository extends SoftDeleteRepository<Opportunity> {

    @Query("SELECT o FROM Opportunity o WHERE o.deleted = false AND o.accountId = :accountId")
    Page<Opportunity> findByAccountId(UUID accountId, Pageable pageable);

    @Query("SELECT o FROM Opportunity o WHERE o.deleted = false AND o.ownerUserId = :ownerId")
    Page<Opportunity> findByOwner(UUID ownerId, Pageable pageable);

    @Query("SELECT o FROM Opportunity o JOIN o.stage s WHERE o.deleted = false AND s.pipeline.id = :pipelineId")
    Page<Opportunity> findByPipeline(UUID pipelineId, Pageable pageable);

    @Query("SELECT o FROM Opportunity o WHERE o.deleted = false AND o.forecastCategory = :category")
    Page<Opportunity> findByForecastCategory(ForecastCategory category, Pageable pageable);

    @Query("SELECT SUM(o.weightedAmount) FROM Opportunity o WHERE o.deleted = false AND o.ownerUserId = :ownerId")
    BigDecimal sumWeightedAmountByOwner(UUID ownerId);

    @Query("SELECT COUNT(o) FROM Opportunity o WHERE o.deleted = false AND o.accountId = :accountId")
    long countByAccountId(UUID accountId);
}
