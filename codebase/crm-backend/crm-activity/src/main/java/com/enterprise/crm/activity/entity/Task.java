package com.enterprise.crm.activity.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "tasks")
public class Task extends BaseAuditEntity {

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private TaskStatus status = TaskStatus.OPEN;

    @Column(nullable = false, length = 10)
    @Enumerated(EnumType.STRING)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Column(name = "assigned_to_user_id")
    private UUID assignedToUserId;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    private Instant dueDate;
    private Instant completedAt;
    private Instant reminderAt;

    /** iCal RRULE string for recurring tasks. */
    @Column(length = 500)
    private String recurrenceRule;

    /** Parent task ID for subtask hierarchy. */
    @Column(name = "parent_task_id")
    private UUID parentTaskId;

    /** Polymorphic reference. */
    @Column(length = 20)
    @Enumerated(EnumType.STRING)
    private Activity.RelatedEntityType relatedEntityType;

    @Column(name = "related_entity_id")
    private UUID relatedEntityId;

    public enum TaskStatus {
        OPEN, IN_PROGRESS, WAITING, COMPLETED, CANCELLED
    }

    public enum TaskPriority {
        LOW, MEDIUM, HIGH, URGENT
    }
}
