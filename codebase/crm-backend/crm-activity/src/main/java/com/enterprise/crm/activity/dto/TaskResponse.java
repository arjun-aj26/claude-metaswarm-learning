package com.enterprise.crm.activity.dto;

import com.enterprise.crm.activity.entity.Activity.RelatedEntityType;
import com.enterprise.crm.activity.entity.Task.TaskPriority;
import com.enterprise.crm.activity.entity.Task.TaskStatus;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class TaskResponse {
    private UUID              id;
    private String            title;
    private String            description;
    private TaskStatus        status;
    private TaskPriority      priority;
    private UUID              assignedToUserId;
    private UUID              ownerUserId;
    private Instant           dueDate;
    private Instant           completedAt;
    private Instant           reminderAt;
    private String            recurrenceRule;
    private UUID              parentTaskId;
    private RelatedEntityType relatedEntityType;
    private UUID              relatedEntityId;
    private Instant           createdAt;
    private Instant           updatedAt;
    private UUID              createdBy;
    private Long              version;
}
