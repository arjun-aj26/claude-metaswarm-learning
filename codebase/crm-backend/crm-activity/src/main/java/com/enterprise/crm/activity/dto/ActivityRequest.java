package com.enterprise.crm.activity.dto;

import com.enterprise.crm.activity.entity.Activity.ActivityType;
import com.enterprise.crm.activity.entity.Activity.RelatedEntityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
public class ActivityRequest {

    @NotNull
    private ActivityType activityType;

    @NotBlank
    @Size(max = 500)
    private String subject;

    private String description;

    private RelatedEntityType relatedEntityType;
    private UUID              relatedEntityId;
    private UUID              ownerUserId;
    private Instant           activityDate;
    private Instant           dueDate;
    private Integer           durationMinutes;
    private String            location;
    private String            callOutcome;
    private String            emailThreadId;
    private Map<String, Object> customFields;
}
