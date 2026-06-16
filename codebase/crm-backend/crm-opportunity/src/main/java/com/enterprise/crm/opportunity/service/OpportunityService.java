package com.enterprise.crm.opportunity.service;

import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.exception.*;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import com.enterprise.crm.opportunity.dto.*;
import com.enterprise.crm.opportunity.entity.*;
import com.enterprise.crm.opportunity.mapper.OpportunityMapper;
import com.enterprise.crm.opportunity.repository.OpportunityRepository;
import com.enterprise.crm.opportunity.repository.PipelineRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OpportunityService {

    private final OpportunityRepository opportunityRepository;
    private final PipelineRepository    pipelineRepository;
    private final OpportunityMapper     mapper;
    private final CrmMetrics            metrics;

    @Transactional(readOnly = true)
    public Page<OpportunityResponse> listOpportunities(CrmPageRequest pageRequest) {
        return opportunityRepository.findAll(pageRequest.toSpringPageable())
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<OpportunityResponse> listByAccount(UUID accountId, CrmPageRequest pageRequest) {
        return opportunityRepository.findByAccountId(accountId, pageRequest.toSpringPageable())
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public OpportunityResponse getById(UUID id) {
        return mapper.toResponse(findOrThrow(id));
    }

    @Transactional
    public OpportunityResponse create(OpportunityRequest request) {
        Pipeline      pipeline = findPipelineOrThrow(request.getPipelineId());
        PipelineStage stage    = resolveStage(pipeline, request.getStageId());

        Opportunity opp = mapper.toEntity(request);
        opp.setPipeline(pipeline);
        opp.setStage(stage);

        CrmPrincipal principal = currentPrincipal();
        if (opp.getOwnerUserId() == null) {
            opp.setOwnerUserId(principal.userId());
        }

        opp.recalculateWeightedAmount();

        Opportunity saved = opportunityRepository.save(opp);
        metrics.recordEntityCreated("opportunity");
        log.info("Opportunity created id={}", saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public OpportunityResponse update(UUID id, OpportunityRequest request) {
        Opportunity opp = findOrThrow(id);

        Pipeline      pipeline = findPipelineOrThrow(request.getPipelineId());
        PipelineStage stage    = resolveStage(pipeline, request.getStageId());

        try {
            mapper.updateEntity(request, opp);
            opp.setPipeline(pipeline);
            opp.setStage(stage);
            opp.recalculateWeightedAmount();
            return mapper.toResponse(opportunityRepository.save(opp));
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new CrmOptimisticLockException("Opportunity", id);
        }
    }

    @Transactional
    public OpportunityResponse moveStage(UUID id, UUID newStageId) {
        Opportunity opp = findOrThrow(id);
        PipelineStage stage = resolveStage(opp.getPipeline(), newStageId);
        opp.setStage(stage);
        opp.recalculateWeightedAmount();
        return mapper.toResponse(opportunityRepository.save(opp));
    }

    @Transactional
    public OpportunityResponse assignOwner(UUID id, UUID newOwnerId) {
        Opportunity opp = findOrThrow(id);
        opp.setOwnerUserId(newOwnerId);
        return mapper.toResponse(opportunityRepository.save(opp));
    }

    @Transactional
    public void delete(UUID id) {
        Opportunity opp = findOrThrow(id);
        opp.softDelete(currentPrincipal().userId());
        opportunityRepository.save(opp);
        log.info("Opportunity soft-deleted id={}", id);
    }

    // -------------------------------------------------------------------------
    // Pipeline management
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<PipelineResponse> listPipelines(CrmPageRequest pageRequest) {
        return pipelineRepository.findAll(pageRequest.toSpringPageable())
                .map(mapper::toPipelineResponse);
    }

    @Transactional(readOnly = true)
    public PipelineResponse getPipelineById(UUID id) {
        Pipeline pipeline = pipelineRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.OPP_PIPELINE_NOT_FOUND, "Pipeline", id));
        return mapper.toPipelineResponse(pipeline);
    }

    @Transactional
    public PipelineResponse createPipeline(PipelineRequest request) {
        if (pipelineRepository.existsByNameAndDeletedFalse(request.getName())) {
            throw new CrmDuplicateException(ErrorCodes.COMMON_DUPLICATE, "Pipeline", request.getName());
        }
        Pipeline pipeline = new Pipeline();
        pipeline.setName(request.getName());
        pipeline.setDescription(request.getDescription());
        pipeline.setDefault(request.isDefault());
        return mapper.toPipelineResponse(pipelineRepository.save(pipeline));
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private Opportunity findOrThrow(UUID id) {
        return opportunityRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.OPP_NOT_FOUND, "Opportunity", id));
    }

    private Pipeline findPipelineOrThrow(UUID pipelineId) {
        return pipelineRepository.findByIdNotDeleted(pipelineId)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.OPP_PIPELINE_NOT_FOUND, "Pipeline", pipelineId));
    }

    private PipelineStage resolveStage(Pipeline pipeline, UUID stageId) {
        return pipeline.getStages().stream()
                .filter(s -> s.getId().equals(stageId))
                .findFirst()
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.OPP_STAGE_NOT_FOUND, "PipelineStage", stageId));
    }

    private CrmPrincipal currentPrincipal() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CrmPrincipal p)) {
            throw new CrmAuthenticationException("Not authenticated");
        }
        return p;
    }
}
