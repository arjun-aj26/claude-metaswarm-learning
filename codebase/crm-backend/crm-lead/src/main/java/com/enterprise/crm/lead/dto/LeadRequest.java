package com.enterprise.crm.lead.dto;

import com.enterprise.crm.lead.entity.Lead.LeadStatus;
import com.enterprise.crm.common.validation.E164Phone;
import com.enterprise.crm.common.validation.IsoCountryCode;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class LeadRequest {

    @NotBlank
    @Size(max = 100)
    private String firstName;

    @NotBlank
    @Size(max = 100)
    private String lastName;

    @Email
    private String email;

    @E164Phone
    private String phone;

    @Size(max = 255)
    private String companyName;

    @Size(max = 100)
    private String title;

    private LeadStatus status;
    private Short leadSourceId;
    private String rating;
    private Short industryId;

    @DecimalMin("0.00")
    private BigDecimal annualRevenue;

    @Min(0)
    private Integer employeeCount;

    @IsoCountryCode
    private String countryIso2;

    private UUID ownerUserId;
    private UUID teamId;
    private UUID campaignId;
    private String utmSource;
    private String utmMedium;
    private String utmCampaign;
    private boolean doNotCall;
    private boolean doNotEmail;
    private Instant nextFollowUpAt;
    private String description;
    private List<String> tags;
    private Map<String, Object> customFields;
}
