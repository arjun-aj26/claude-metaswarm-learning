package com.enterprise.crm.activity.repository;

import com.enterprise.crm.activity.entity.Activity;
import com.enterprise.crm.activity.entity.Activity.ActivityType;
import com.enterprise.crm.activity.entity.Activity.RelatedEntityType;
import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ActivityRepository extends SoftDeleteRepository<Activity> {

    @Query("SELECT a FROM Activity a WHERE a.deleted = false AND a.relatedEntityType = :entityType AND a.relatedEntityId = :entityId")
    Page<Activity> findByRelatedEntity(RelatedEntityType entityType, UUID entityId, Pageable pageable);

    @Query("SELECT a FROM Activity a WHERE a.deleted = false AND a.ownerUserId = :ownerId")
    Page<Activity> findByOwner(UUID ownerId, Pageable pageable);

    @Query("SELECT a FROM Activity a WHERE a.deleted = false AND a.activityType = :type")
    Page<Activity> findByType(ActivityType type, Pageable pageable);

    long countByRelatedEntityTypeAndRelatedEntityIdAndDeletedFalse(RelatedEntityType type, UUID entityId);
}
