package com.enterprise.crm.opportunity.dto;

import com.enterprise.crm.common.validation.IsoCurrencyCode;
import com.enterprise.crm.opportunity.entity.Opportunity.ForecastCategory;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class OpportunityRequest {

    @NotBlank
    @Size(max = 255)
    private String name;

    @NotNull
    private UUID accountId;

    @NotNull
    private UUID pipelineId;

    @NotNull
    private UUID stageId;

    @DecimalMin("0.00")
    private BigDecimal amount;

    @IsoCurrencyCode
    private String currencyCode;

    private LocalDate closeDate;

    private ForecastCategory forecastCategory;

    @Size(max = 2000)
    private String description;

    private UUID ownerUserId;
    private UUID teamId;
    private UUID sourceLeadId;
    private List<String> competitorNames;
    private Map<String, Object> customFields;
}
