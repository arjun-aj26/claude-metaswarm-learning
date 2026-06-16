package com.enterprise.crm.opportunity.dto;

import com.enterprise.crm.opportunity.entity.PipelineStage.StageType;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class PipelineStageResponse {
    private UUID      id;
    private UUID      pipelineId;
    private String    name;
    private String    description;
    private int       displayOrder;
    private int       probability;
    private StageType stageType;
    private Instant   createdAt;
    private Instant   updatedAt;
    private Long      version;
}
