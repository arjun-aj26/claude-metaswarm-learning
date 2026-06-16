package com.enterprise.crm.lead.service;

import com.enterprise.crm.account.dto.AccountRequest;
import com.enterprise.crm.account.dto.AccountResponse;
import com.enterprise.crm.account.dto.ContactRequest;
import com.enterprise.crm.account.dto.ContactResponse;
import com.enterprise.crm.account.service.AccountService;
import com.enterprise.crm.account.service.ContactService;
import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.exception.*;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import com.enterprise.crm.lead.dto.LeadConvertRequest;
import com.enterprise.crm.lead.dto.LeadRequest;
import com.enterprise.crm.lead.dto.LeadResponse;
import com.enterprise.crm.lead.entity.Lead;
import com.enterprise.crm.lead.entity.Lead.LeadStatus;
import com.enterprise.crm.lead.mapper.LeadMapper;
import com.enterprise.crm.lead.repository.LeadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LeadService {

    private final LeadRepository     leadRepository;
    private final LeadMapper         leadMapper;
    private final AccountService     accountService;
    private final ContactService     contactService;
    private final LeadScoringService leadScoringService;
    private final CrmMetrics         metrics;

    @Transactional(readOnly = true)
    public Page<LeadResponse> listLeads(CrmPageRequest pageRequest) {
        return leadRepository.findAll(pageRequest.toSpringPageable())
                .map(leadMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<LeadResponse> listByStatus(LeadStatus status, CrmPageRequest pageRequest) {
        return leadRepository.findByStatus(status, pageRequest.toSpringPageable())
                .map(leadMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeadResponse getById(UUID id) {
        return leadMapper.toResponse(findLeadOrThrow(id));
    }

    @Transactional
    public LeadResponse create(LeadRequest request) {
        if (request.getEmail() != null) {
            String hash = hashEmail(request.getEmail());
            if (leadRepository.existsByEmailHashAndDeletedFalse(hash)) {
                throw new CrmDuplicateException("Lead", "email", request.getEmail());
            }
        }

        Lead lead = leadMapper.toEntity(request);
        lead.setStatus(request.getStatus() != null ? request.getStatus() : LeadStatus.NEW);

        if (request.getEmail() != null) {
            lead.setEmailHash(hashEmail(request.getEmail()));
        }

        CrmPrincipal principal = currentPrincipal();
        if (lead.getOwnerUserId() == null) {
            lead.setOwnerUserId(principal.userId());
        }

        Lead saved = leadRepository.save(lead);
        metrics.recordEntityCreated("lead");
        leadScoringService.scheduleScoring(saved.getId());
        log.info("Lead created id={} by userId={}", saved.getId(), principal.userId());
        return leadMapper.toResponse(saved);
    }

    @Transactional
    public LeadResponse update(UUID id, LeadRequest request) {
        Lead lead = findLeadOrThrow(id);

        if (lead.isConverted()) {
            throw new CrmBusinessException(ErrorCodes.LEAD_ALREADY_CONVERTED,
                    "Converted leads cannot be modified");
        }

        if (request.getEmail() != null) {
            String newHash = hashEmail(request.getEmail());
            if (!newHash.equals(lead.getEmailHash())) {
                if (leadRepository.existsByEmailHashAndDeletedFalse(newHash)) {
                    throw new CrmDuplicateException("Lead", "email", request.getEmail());
                }
                lead.setEmailHash(newHash);
            }
        }

        try {
            leadMapper.updateEntity(request, lead);
            Lead saved = leadRepository.save(lead);
            leadScoringService.scheduleScoring(saved.getId());
            return leadMapper.toResponse(saved);
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new CrmOptimisticLockException("Lead", id);
        }
    }

    @Transactional
    public void delete(UUID id) {
        Lead lead = findLeadOrThrow(id);
        if (lead.isConverted()) {
            throw new CrmBusinessException(ErrorCodes.LEAD_ALREADY_CONVERTED,
                    "Converted leads cannot be deleted");
        }
        lead.softDelete(currentPrincipal().userId());
        leadRepository.save(lead);
        log.info("Lead soft-deleted id={}", id);
    }

    @Transactional
    public LeadResponse updateStatus(UUID id, LeadStatus newStatus) {
        Lead lead = findLeadOrThrow(id);
        if (lead.isConverted()) {
            throw new CrmBusinessException(ErrorCodes.LEAD_ALREADY_CONVERTED,
                    "Cannot change status of a converted lead");
        }
        lead.setStatus(newStatus);
        return leadMapper.toResponse(leadRepository.save(lead));
    }

    @Transactional
    public LeadResponse convert(UUID id, LeadConvertRequest convertRequest) {
        Lead lead = findLeadOrThrow(id);

        if (lead.isConverted()) {
            throw new CrmBusinessException(ErrorCodes.LEAD_ALREADY_CONVERTED,
                    "Lead has already been converted");
        }

        Authentication auth      = SecurityContextHolder.getContext().getAuthentication();
        CrmPrincipal   principal = currentPrincipal();

        // Step 1: Resolve or create the target Account
        UUID accountId;
        if (convertRequest.getAction() == LeadConvertRequest.ConvertAction.USE_EXISTING_ACCOUNT) {
            if (convertRequest.getExistingAccountId() == null) {
                throw new CrmValidationException("existingAccountId", "REQUIRED",
                        "existingAccountId is required when action is USE_EXISTING_ACCOUNT");
            }
            accountId = convertRequest.getExistingAccountId();
            accountService.getById(accountId); // validates existence
        } else {
            String accountName = convertRequest.getNewAccountName() != null
                    ? convertRequest.getNewAccountName()
                    : lead.getCompanyName();
            if (accountName == null || accountName.isBlank()) {
                throw new CrmValidationException("newAccountName", "REQUIRED",
                        "newAccountName is required when creating a new account from a lead without a company name");
            }
            AccountRequest acctReq = new AccountRequest();
            acctReq.setName(accountName);
            acctReq.setCountryIso2(lead.getCountryIso2());
            acctReq.setWebsite(lead.getWebsite());
            acctReq.setAnnualRevenue(lead.getAnnualRevenue());
            acctReq.setEmployeeCount(lead.getEmployeeCount());
            acctReq.setIndustryId(lead.getIndustryId());
            UUID ownerId = convertRequest.getNewOwnerUserId() != null
                    ? convertRequest.getNewOwnerUserId()
                    : principal.userId();
            acctReq.setOwnerUserId(ownerId);
            AccountResponse createdAccount = accountService.create(acctReq, auth);
            accountId = createdAccount.getId();
        }

        // Step 2: Optionally create a Contact
        UUID contactId = null;
        if (convertRequest.isCreateContact()) {
            ContactRequest contactReq = new ContactRequest();
            contactReq.setAccountId(accountId);
            contactReq.setFirstName(lead.getFirstName());
            contactReq.setLastName(lead.getLastName());
            contactReq.setEmail(lead.getEmail());
            contactReq.setPhoneMobile(lead.getPhone());
            contactReq.setTitle(lead.getTitle());
            contactReq.setCountryIso2(lead.getCountryIso2());
            contactReq.setOwnerUserId(convertRequest.getNewOwnerUserId() != null
                    ? convertRequest.getNewOwnerUserId()
                    : principal.userId());
            ContactResponse createdContact = contactService.create(contactReq, auth);
            contactId = createdContact.getId();
        }

        // Step 3: Mark lead as converted
        lead.setConverted(true);
        lead.setConvertedAt(Instant.now());
        lead.setConvertedAccountId(accountId);
        lead.setConvertedContactId(contactId);
        lead.setConvertedBy(principal.userId());
        lead.setStatus(LeadStatus.CONVERTED);

        Lead saved = leadRepository.save(lead);
        log.info("Lead converted id={} accountId={} contactId={} by userId={}",
                id, accountId, contactId, principal.userId());
        return leadMapper.toResponse(saved);
    }

    @Transactional
    public LeadResponse assignOwner(UUID id, UUID newOwnerId) {
        Lead lead = findLeadOrThrow(id);
        lead.setOwnerUserId(newOwnerId);
        return leadMapper.toResponse(leadRepository.save(lead));
    }

    // -------------------------------------------------------------------------

    private Lead findLeadOrThrow(UUID id) {
        return leadRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.LEAD_NOT_FOUND, "Lead", id));
    }

    private CrmPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CrmPrincipal principal)) {
            throw new CrmAuthenticationException("Not authenticated");
        }
        return principal;
    }

    private String hashEmail(String email) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(email.toLowerCase().trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
