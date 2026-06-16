package com.enterprise.crm.opportunity.service;

import com.enterprise.crm.common.exception.CrmNotFoundException;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import com.enterprise.crm.opportunity.dto.OpportunityRequest;
import com.enterprise.crm.opportunity.dto.OpportunityResponse;
import com.enterprise.crm.opportunity.entity.Opportunity;
import com.enterprise.crm.opportunity.entity.Pipeline;
import com.enterprise.crm.opportunity.entity.PipelineStage;
import com.enterprise.crm.opportunity.entity.PipelineStage.StageType;
import com.enterprise.crm.opportunity.mapper.OpportunityMapper;
import com.enterprise.crm.opportunity.repository.OpportunityRepository;
import com.enterprise.crm.opportunity.repository.PipelineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpportunityServiceTest {

    @Mock OpportunityRepository opportunityRepository;
    @Mock PipelineRepository    pipelineRepository;
    @Mock OpportunityMapper     mapper;
    @Mock CrmMetrics            metrics;

    @InjectMocks OpportunityService opportunityService;

    private static final UUID OPP_ID      = UUID.randomUUID();
    private static final UUID PIPELINE_ID = UUID.randomUUID();
    private static final UUID STAGE_ID    = UUID.randomUUID();
    private static final UUID ACCOUNT_ID  = UUID.randomUUID();
    private static final UUID USER_ID     = UUID.randomUUID();
    private static final UUID TENANT_ID   = UUID.randomUUID();

    @BeforeEach
    void setUpSecurityContext() {
        CrmPrincipal principal = new CrmPrincipal(
                USER_ID, TENANT_ID, "slug", "user@example.com",
                Set.of("SALES_REP"), Set.of("OPP_WRITE"), "STANDARD");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    // -------------------------------------------------------------------------
    // getById
    // -------------------------------------------------------------------------

    @Nested
    class GetById {

        @Test
        void returnsResponse_whenOpportunityExists() {
            Opportunity opp   = buildOpportunity();
            OpportunityResponse resp = new OpportunityResponse();

            when(opportunityRepository.findByIdNotDeleted(OPP_ID)).thenReturn(Optional.of(opp));
            when(mapper.toResponse(opp)).thenReturn(resp);

            assertThat(opportunityService.getById(OPP_ID)).isSameAs(resp);
        }

        @Test
        void throwsNotFound_whenMissing() {
            when(opportunityRepository.findByIdNotDeleted(OPP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> opportunityService.getById(OPP_ID))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // create
    // -------------------------------------------------------------------------

    @Nested
    class Create {

        @Test
        void createsOpportunity_withWeightedAmount() {
            Pipeline pipeline = buildPipeline();
            OpportunityRequest request = buildRequest();

            Opportunity opp  = buildOpportunity();
            opp.setPipeline(pipeline);
            opp.setStage(pipeline.getStages().get(0));
            opp.setAmount(new BigDecimal("10000"));

            OpportunityResponse resp = new OpportunityResponse();

            when(pipelineRepository.findByIdNotDeleted(PIPELINE_ID)).thenReturn(Optional.of(pipeline));
            when(mapper.toEntity(request)).thenReturn(opp);
            when(opportunityRepository.save(opp)).thenReturn(opp);
            when(mapper.toResponse(opp)).thenReturn(resp);

            assertThat(opportunityService.create(request)).isSameAs(resp);
            verify(metrics).recordEntityCreated("opportunity");
            // weighted amount is computed before save
            assertThat(opp.getWeightedAmount()).isNotNull();
        }

        @Test
        void throwsNotFound_whenPipelineMissing() {
            when(pipelineRepository.findByIdNotDeleted(PIPELINE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> opportunityService.create(buildRequest()))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // delete
    // -------------------------------------------------------------------------

    @Nested
    class Delete {

        @Test
        void softDeletesOpportunity() {
            Opportunity opp = buildOpportunity();
            when(opportunityRepository.findByIdNotDeleted(OPP_ID)).thenReturn(Optional.of(opp));

            opportunityService.delete(OPP_ID);

            assertThat(opp.isDeleted()).isTrue();
            verify(opportunityRepository).save(opp);
        }

        @Test
        void throwsNotFound_whenMissing() {
            when(opportunityRepository.findByIdNotDeleted(OPP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> opportunityService.delete(OPP_ID))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Pipeline buildPipeline() {
        PipelineStage stage = new PipelineStage();
        stage.setId(STAGE_ID);
        stage.setName("Qualification");
        stage.setProbability(30);
        stage.setStageType(StageType.OPEN);
        stage.setDisplayOrder(1);

        Pipeline pipeline = new Pipeline();
        pipeline.setId(PIPELINE_ID);
        pipeline.setName("Default Pipeline");

        List<PipelineStage> stages = new ArrayList<>();
        stages.add(stage);
        stage.setPipeline(pipeline);
        pipeline.setStages(stages);
        return pipeline;
    }

    private Opportunity buildOpportunity() {
        Opportunity opp = new Opportunity();
        opp.setId(OPP_ID);
        opp.setName("Big Deal");
        opp.setAccountId(ACCOUNT_ID);
        opp.setOwnerUserId(USER_ID);
        return opp;
    }

    private OpportunityRequest buildRequest() {
        OpportunityRequest req = new OpportunityRequest();
        req.setName("Big Deal");
        req.setAccountId(ACCOUNT_ID);
        req.setPipelineId(PIPELINE_ID);
        req.setStageId(STAGE_ID);
        req.setAmount(new BigDecimal("10000"));
        return req;
    }
}
