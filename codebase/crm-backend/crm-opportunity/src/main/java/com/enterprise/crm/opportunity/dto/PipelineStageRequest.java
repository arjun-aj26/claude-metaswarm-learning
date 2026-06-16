package com.enterprise.crm.opportunity.dto;

import com.enterprise.crm.opportunity.entity.PipelineStage.StageType;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class PipelineStageRequest {

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull
    @Min(0)
    private Integer displayOrder;

    @NotNull
    @Min(0) @Max(100)
    private Integer probability;

    @NotNull
    private StageType stageType;
}
