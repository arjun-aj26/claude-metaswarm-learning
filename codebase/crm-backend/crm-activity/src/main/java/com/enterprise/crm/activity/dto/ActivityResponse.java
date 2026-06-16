package com.enterprise.crm.activity.dto;

import com.enterprise.crm.activity.entity.Activity.ActivityType;
import com.enterprise.crm.activity.entity.Activity.RelatedEntityType;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class ActivityResponse {
    private UUID              id;
    private ActivityType      activityType;
    private String            subject;
    private String            description;
    private RelatedEntityType relatedEntityType;
    private UUID              relatedEntityId;
    private UUID              ownerUserId;
    private Instant           activityDate;
    private Instant           dueDate;
    private Instant           completedAt;
    private boolean           completed;
    private Integer           durationMinutes;
    private String            location;
    private String            callOutcome;
    private String            emailThreadId;
    private String            aiSummary;
    private String            aiSentiment;
    private String            aiNextSteps;
    private Map<String, Object> customFields;
    private List<AttachmentResponse> attachments;
    private Instant           createdAt;
    private Instant           updatedAt;
    private UUID              createdBy;
    private Long              version;
}
