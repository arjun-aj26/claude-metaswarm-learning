package com.enterprise.crm.lead.dto;

import com.enterprise.crm.lead.entity.Lead.LeadStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class LeadResponse {
    private UUID id;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private String phone;
    private String companyName;
    private String title;
    private LeadStatus status;
    private Short leadSourceId;
    private String rating;
    private Short industryId;
    private Integer score;
    private UUID scoringModelId;
    private Map<String, Object> scoreBreakdown;
    private Instant scoreUpdatedAt;
    private UUID ownerUserId;
    private UUID teamId;
    private boolean converted;
    private Instant convertedAt;
    private UUID convertedAccountId;
    private UUID convertedContactId;
    private BigDecimal annualRevenue;
    private Integer employeeCount;
    private String countryIso2;
    private boolean doNotCall;
    private boolean doNotEmail;
    private Instant lastContactedAt;
    private Instant nextFollowUpAt;
    private String description;
    private List<String> tags;
    private Map<String, Object> customFields;
    private Instant createdAt;
    private Instant updatedAt;
    private UUID createdBy;
    private Long version;
}
