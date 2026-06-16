package com.enterprise.crm.lead.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "leads")
@Getter
@Setter
@NoArgsConstructor
public class Lead extends BaseAuditEntity {

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(columnDefinition = "text")
    private String email;           // PII: encrypted at app layer

    @Column(name = "email_hash")
    private String emailHash;

    @Column(columnDefinition = "text")
    private String phone;           // PII: encrypted at app layer

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(length = 100)
    private String title;

    @Column(nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private LeadStatus status = LeadStatus.NEW;

    @Column(name = "lead_source_id")
    private Short leadSourceId;

    @Column(length = 10)
    private String rating = "COLD";

    @Column(name = "industry_id")
    private Short industryId;

    @Column(nullable = false)
    private Integer score = 0;

    @Column(name = "scoring_model_id")
    private UUID scoringModelId;

    @Type(JsonBinaryType.class)
    @Column(name = "score_breakdown", columnDefinition = "jsonb")
    private Map<String, Object> scoreBreakdown = new HashMap<>();

    @Column(name = "score_updated_at")
    private Instant scoreUpdatedAt;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "team_id")
    private UUID teamId;

    @Column(nullable = false)
    private Boolean converted = false;

    @Column(name = "converted_at")
    private Instant convertedAt;

    @Column(name = "converted_account_id")
    private UUID convertedAccountId;

    @Column(name = "converted_contact_id")
    private UUID convertedContactId;

    @Column(name = "converted_by")
    private UUID convertedBy;

    @Column(name = "annual_revenue", precision = 18, scale = 2)
    private BigDecimal annualRevenue;

    @Column(name = "employee_count")
    private Integer employeeCount;

    @Column(name = "country_iso2", length = 2)
    private String countryIso2;

    @Column(length = 500)
    private String website;

    @Column(name = "campaign_id")
    private UUID campaignId;

    @Column(name = "utm_source", length = 100)
    private String utmSource;

    @Column(name = "utm_medium", length = 100)
    private String utmMedium;

    @Column(name = "utm_campaign", length = 100)
    private String utmCampaign;

    @Column(name = "do_not_call", nullable = false)
    private boolean doNotCall = false;

    @Column(name = "do_not_email", nullable = false)
    private boolean doNotEmail = false;

    @Column(name = "last_contacted_at")
    private Instant lastContactedAt;

    @Column(name = "next_follow_up_at")
    private Instant nextFollowUpAt;

    @Column(columnDefinition = "text")
    private String description;

    @Type(ListArrayType.class)
    @Column(name = "tags", columnDefinition = "text[]")
    private List<String> tags = new ArrayList<>();

    @Type(JsonBinaryType.class)
    @Column(name = "custom_fields", columnDefinition = "jsonb")
    private Map<String, Object> customFields = new HashMap<>();

    @Transient
    public String getFullName() {
        return firstName + " " + lastName;
    }

    public enum LeadStatus {
        NEW, CONTACTED, WORKING, QUALIFIED, UNQUALIFIED, CONVERTED, RECYCLED
    }
}
