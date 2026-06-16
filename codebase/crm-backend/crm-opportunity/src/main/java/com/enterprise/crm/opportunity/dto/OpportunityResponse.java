package com.enterprise.crm.opportunity.dto;

import com.enterprise.crm.opportunity.entity.Opportunity.ForecastCategory;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class OpportunityResponse {
    private UUID             id;
    private String           name;
    private UUID             accountId;
    private UUID             pipelineId;
    private String           pipelineName;
    private UUID             stageId;
    private String           stageName;
    private int              stageProbability;
    private BigDecimal       amount;
    private BigDecimal       weightedAmount;
    private String           currencyCode;
    private LocalDate        closeDate;
    private ForecastCategory forecastCategory;
    private String           description;
    private UUID             ownerUserId;
    private UUID             teamId;
    private UUID             sourceLeadId;
    private List<String>     competitorNames;
    private Map<String, Object> customFields;
    private List<LineItemResponse> lineItems;
    private Instant          createdAt;
    private Instant          updatedAt;
    private UUID             createdBy;
    private Long             version;
}
