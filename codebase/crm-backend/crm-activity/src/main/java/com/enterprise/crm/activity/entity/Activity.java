package com.enterprise.crm.activity.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "activities")
public class Activity extends BaseAuditEntity {

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private ActivityType activityType;

    @Column(nullable = false, length = 500)
    private String subject;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** Polymorphic FK — the related entity type. */
    @Column(length = 20)
    @Enumerated(EnumType.STRING)
    private RelatedEntityType relatedEntityType;

    @Column(name = "related_entity_id")
    private UUID relatedEntityId;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    private Instant activityDate;
    private Instant dueDate;
    private Instant completedAt;

    @Column(nullable = false)
    private boolean completed = false;

    /** Duration in minutes (for calls/meetings). */
    private Integer durationMinutes;

    private String location;
    private String callOutcome;
    private String emailThreadId;

    // AI enrichment — populated asynchronously
    @Column(name = "ai_summary", columnDefinition = "TEXT")
    private String aiSummary;

    @Column(name = "ai_sentiment", length = 20)
    private String aiSentiment;

    @Column(name = "ai_next_steps", columnDefinition = "TEXT")
    private String aiNextSteps;

    @Type(JsonBinaryType.class)
    @Column(name = "custom_fields")
    private java.util.Map<String, Object> customFields;

    @OneToMany(mappedBy = "activity", cascade = CascadeType.ALL, orphanRemoval = true,
               fetch = FetchType.LAZY)
    private List<ActivityAttachment> attachments;

    public enum ActivityType {
        CALL, EMAIL, MEETING, NOTE, TASK, DEMO, SITE_VISIT, LINKEDIN, SMS, OTHER
    }

    public enum RelatedEntityType {
        ACCOUNT, CONTACT, LEAD, OPPORTUNITY
    }
}
