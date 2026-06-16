package com.enterprise.crm.activity.repository;

import com.enterprise.crm.activity.entity.ActivityAttachment;
import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ActivityAttachmentRepository extends SoftDeleteRepository<ActivityAttachment> {

    @Query("SELECT a FROM ActivityAttachment a WHERE a.deleted = false AND a.activity.id = :activityId")
    List<ActivityAttachment> findByActivityId(UUID activityId);

    Optional<ActivityAttachment> findByS3KeyAndDeletedFalse(String s3Key);
}
