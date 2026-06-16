package com.enterprise.crm.lead.service;

import com.enterprise.crm.account.service.AccountService;
import com.enterprise.crm.account.service.ContactService;
import com.enterprise.crm.common.exception.CrmBusinessException;
import com.enterprise.crm.common.exception.CrmDuplicateException;
import com.enterprise.crm.common.exception.CrmNotFoundException;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import com.enterprise.crm.lead.dto.LeadConvertRequest;
import com.enterprise.crm.lead.dto.LeadRequest;
import com.enterprise.crm.lead.dto.LeadResponse;
import com.enterprise.crm.lead.entity.Lead;
import com.enterprise.crm.lead.entity.Lead.LeadStatus;
import com.enterprise.crm.lead.mapper.LeadMapper;
import com.enterprise.crm.lead.repository.LeadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeadServiceTest {

    @Mock LeadRepository     leadRepository;
    @Mock LeadMapper         leadMapper;
    @Mock AccountService     accountService;
    @Mock ContactService     contactService;
    @Mock LeadScoringService leadScoringService;
    @Mock CrmMetrics         metrics;

    @InjectMocks LeadService leadService;

    private static final UUID LEAD_ID   = UUID.randomUUID();
    private static final UUID USER_ID   = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();

    @BeforeEach
    void setUpSecurityContext() {
        CrmPrincipal principal = new CrmPrincipal(
                USER_ID, TENANT_ID, "tenant-slug",
                "user@example.com", Set.of("SALES_REP"), Set.of("LEAD_WRITE"), "STANDARD");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    // -------------------------------------------------------------------------
    // getById
    // -------------------------------------------------------------------------

    @Nested
    class GetById {

        @Test
        void returnsResponse_whenLeadExists() {
            Lead lead         = buildLead();
            LeadResponse resp = new LeadResponse();
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.of(lead));
            when(leadMapper.toResponse(lead)).thenReturn(resp);

            assertThat(leadService.getById(LEAD_ID)).isSameAs(resp);
        }

        @Test
        void throwsNotFound_whenLeadMissing() {
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> leadService.getById(LEAD_ID))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // create
    // -------------------------------------------------------------------------

    @Nested
    class Create {

        @Test
        void createsLead_andTriggersScoring() {
            LeadRequest request = new LeadRequest();
            request.setFirstName("Jane");
            request.setLastName("Doe");

            Lead lead         = buildLead();
            LeadResponse resp = new LeadResponse();

            when(leadMapper.toEntity(request)).thenReturn(lead);
            when(leadRepository.save(lead)).thenReturn(lead);
            when(leadMapper.toResponse(lead)).thenReturn(resp);

            LeadResponse result = leadService.create(request);

            assertThat(result).isSameAs(resp);
            verify(metrics).recordEntityCreated("lead");
            verify(leadScoringService).scheduleScoring(LEAD_ID);
        }

        @Test
        void throwsDuplicate_whenEmailAlreadyExists() {
            LeadRequest request = new LeadRequest();
            request.setFirstName("Jane");
            request.setLastName("Doe");
            request.setEmail("jane@example.com");

            Lead lead = buildLead();
            when(leadMapper.toEntity(request)).thenReturn(lead);
            when(leadRepository.existsByEmailHashAndDeletedFalse(any())).thenReturn(true);

            assertThatThrownBy(() -> leadService.create(request))
                    .isInstanceOf(CrmDuplicateException.class);

            verify(leadRepository, never()).save(any());
        }
    }

    // -------------------------------------------------------------------------
    // update
    // -------------------------------------------------------------------------

    @Nested
    class Update {

        @Test
        void updatesLead_andTriggersScoring() {
            Lead lead         = buildLead();
            LeadResponse resp = new LeadResponse();
            LeadRequest req   = new LeadRequest();
            req.setFirstName("Updated");
            req.setLastName("Name");

            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.of(lead));
            when(leadRepository.save(lead)).thenReturn(lead);
            when(leadMapper.toResponse(lead)).thenReturn(resp);

            assertThat(leadService.update(LEAD_ID, req)).isSameAs(resp);
            verify(leadScoringService).scheduleScoring(LEAD_ID);
        }

        @Test
        void throwsBusiness_whenLeadAlreadyConverted() {
            Lead lead = buildLead();
            lead.setConverted(true);
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.of(lead));

            assertThatThrownBy(() -> leadService.update(LEAD_ID, new LeadRequest()))
                    .isInstanceOf(CrmBusinessException.class);
        }
    }

    // -------------------------------------------------------------------------
    // delete
    // -------------------------------------------------------------------------

    @Nested
    class Delete {

        @Test
        void softDeletesLead() {
            Lead lead = buildLead();
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.of(lead));

            leadService.delete(LEAD_ID);

            assertThat(lead.isDeleted()).isTrue();
            assertThat(lead.getDeletedAt()).isNotNull();
            verify(leadRepository).save(lead);
        }

        @Test
        void throwsNotFound_whenLeadMissing() {
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> leadService.delete(LEAD_ID))
                    .isInstanceOf(CrmNotFoundException.class);
        }

        @Test
        void throwsBusiness_whenConvertedLeadDeleted() {
            Lead lead = buildLead();
            lead.setConverted(true);
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.of(lead));

            assertThatThrownBy(() -> leadService.delete(LEAD_ID))
                    .isInstanceOf(CrmBusinessException.class);
        }
    }

    // -------------------------------------------------------------------------
    // convert
    // -------------------------------------------------------------------------

    @Nested
    class Convert {

        @Test
        void throwsBusiness_whenAlreadyConverted() {
            Lead lead = buildLead();
            lead.setConverted(true);
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.of(lead));

            LeadConvertRequest req = new LeadConvertRequest();
            req.setAction(LeadConvertRequest.ConvertAction.USE_EXISTING_ACCOUNT);
            req.setExistingAccountId(UUID.randomUUID());

            assertThatThrownBy(() -> leadService.convert(LEAD_ID, req))
                    .isInstanceOf(CrmBusinessException.class);
        }

        @Test
        void throwsNotFound_whenLeadMissing() {
            when(leadRepository.findByIdNotDeleted(LEAD_ID)).thenReturn(Optional.empty());

            LeadConvertRequest req = new LeadConvertRequest();
            req.setAction(LeadConvertRequest.ConvertAction.USE_EXISTING_ACCOUNT);
            req.setExistingAccountId(UUID.randomUUID());

            assertThatThrownBy(() -> leadService.convert(LEAD_ID, req))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Lead buildLead() {
        Lead lead = new Lead();
        lead.setId(LEAD_ID);
        lead.setFirstName("Jane");
        lead.setLastName("Doe");
        lead.setStatus(LeadStatus.NEW);
        lead.setOwnerUserId(USER_ID);
        return lead;
    }
}
