package com.enterprise.crm.opportunity.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class PipelineResponse {
    private UUID            id;
    private String          name;
    private String          description;
    private boolean         isDefault;
    private boolean         isActive;
    private List<PipelineStageResponse> stages;
    private Instant         createdAt;
    private Instant         updatedAt;
    private Long            version;
}
