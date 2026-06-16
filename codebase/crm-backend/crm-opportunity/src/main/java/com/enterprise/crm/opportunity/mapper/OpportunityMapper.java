package com.enterprise.crm.opportunity.mapper;

import com.enterprise.crm.opportunity.dto.*;
import com.enterprise.crm.opportunity.entity.LineItem;
import com.enterprise.crm.opportunity.entity.Opportunity;
import com.enterprise.crm.opportunity.entity.Pipeline;
import com.enterprise.crm.opportunity.entity.PipelineStage;
import org.mapstruct.*;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface OpportunityMapper {

    @Mapping(target = "pipelineId",        source = "pipeline.id")
    @Mapping(target = "pipelineName",      source = "pipeline.name")
    @Mapping(target = "stageId",           source = "stage.id")
    @Mapping(target = "stageName",         source = "stage.name")
    @Mapping(target = "stageProbability",  source = "stage.probability")
    OpportunityResponse toResponse(Opportunity opportunity);

    @Mapping(target = "id",             ignore = true)
    @Mapping(target = "pipeline",       ignore = true)
    @Mapping(target = "stage",          ignore = true)
    @Mapping(target = "weightedAmount", ignore = true)
    @Mapping(target = "lineItems",      ignore = true)
    @Mapping(target = "version",        ignore = true)
    @Mapping(target = "createdAt",      ignore = true)
    @Mapping(target = "updatedAt",      ignore = true)
    @Mapping(target = "createdBy",      ignore = true)
    @Mapping(target = "updatedBy",      ignore = true)
    @Mapping(target = "deleted",        ignore = true)
    @Mapping(target = "deletedAt",      ignore = true)
    Opportunity toEntity(OpportunityRequest request);

    @Mapping(target = "id",             ignore = true)
    @Mapping(target = "pipeline",       ignore = true)
    @Mapping(target = "stage",          ignore = true)
    @Mapping(target = "weightedAmount", ignore = true)
    @Mapping(target = "lineItems",      ignore = true)
    @Mapping(target = "version",        ignore = true)
    @Mapping(target = "createdAt",      ignore = true)
    @Mapping(target = "updatedAt",      ignore = true)
    @Mapping(target = "createdBy",      ignore = true)
    @Mapping(target = "updatedBy",      ignore = true)
    @Mapping(target = "deleted",        ignore = true)
    @Mapping(target = "deletedAt",      ignore = true)
    void updateEntity(OpportunityRequest request, @MappingTarget Opportunity opportunity);

    @Mapping(target = "pipelineId", source = "pipeline.id")
    PipelineResponse toPipelineResponse(Pipeline pipeline);

    @Mapping(target = "pipelineId", source = "pipeline.id")
    PipelineStageResponse toStageResponse(PipelineStage stage);

    @Mapping(target = "opportunityId", source = "opportunity.id")
    LineItemResponse toLineItemResponse(LineItem lineItem);

    @Mapping(target = "id",          ignore = true)
    @Mapping(target = "opportunity", ignore = true)
    @Mapping(target = "totalPrice",  ignore = true)
    @Mapping(target = "version",     ignore = true)
    @Mapping(target = "createdAt",   ignore = true)
    @Mapping(target = "updatedAt",   ignore = true)
    @Mapping(target = "createdBy",   ignore = true)
    @Mapping(target = "updatedBy",   ignore = true)
    @Mapping(target = "deleted",     ignore = true)
    @Mapping(target = "deletedAt",   ignore = true)
    LineItem toLineItemEntity(LineItemRequest request);
}
