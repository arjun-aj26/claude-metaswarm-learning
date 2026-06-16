package com.enterprise.crm.opportunity.controller;

import com.enterprise.crm.common.dto.ApiResponse;
import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.multitenancy.TenantContext;
import com.enterprise.crm.common.ratelimit.RateLimit;
import com.enterprise.crm.opportunity.dto.*;
import com.enterprise.crm.opportunity.service.OpportunityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Opportunities", description = "Opportunity pipeline management")
@RestController
@RequestMapping("/api/v1/opportunities")
@RateLimit(endpointGroup = "DEFAULT")
@RequiredArgsConstructor
public class OpportunityController {

    private final OpportunityService opportunityService;

    // -------------------------------------------------------------------------
    // Opportunity CRUD
    // -------------------------------------------------------------------------

    @Operation(summary = "List opportunities with pagination")
    @GetMapping
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<List<OpportunityResponse>>> listOpportunities(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);
        Page<OpportunityResponse> result = opportunityService.listOpportunities(pageRequest);
        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "List opportunities for an account")
    @GetMapping("/by-account/{accountId}")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<List<OpportunityResponse>>> listByAccount(
            @PathVariable UUID accountId,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);
        Page<OpportunityResponse> result = opportunityService.listByAccount(accountId, pageRequest);
        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Get opportunity by ID")
    @GetMapping("/{id}")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<OpportunityResponse>> getOpportunity(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                opportunityService.getById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Create a new opportunity")
    @PostMapping
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<OpportunityResponse>> createOpportunity(
            @Valid @RequestBody OpportunityRequest request) {
        long start = System.currentTimeMillis();
        OpportunityResponse created = opportunityService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @Operation(summary = "Update an opportunity")
    @PutMapping("/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<OpportunityResponse>> updateOpportunity(
            @PathVariable UUID id,
            @Valid @RequestBody OpportunityRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                opportunityService.update(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Move opportunity to a different pipeline stage")
    @PatchMapping("/{id}/stage")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<OpportunityResponse>> moveStage(
            @PathVariable UUID id,
            @RequestParam UUID stageId) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                opportunityService.moveStage(id, stageId), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Reassign opportunity owner")
    @PatchMapping("/{id}/owner")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<OpportunityResponse>> assignOwner(
            @PathVariable UUID id,
            @RequestParam UUID ownerUserId) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                opportunityService.assignOwner(id, ownerUserId), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Delete (soft) an opportunity")
    @DeleteMapping("/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<Void> deleteOpportunity(@PathVariable UUID id) {
        opportunityService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // Pipeline management
    // -------------------------------------------------------------------------

    @Operation(summary = "List all pipelines")
    @GetMapping("/pipelines")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<List<PipelineResponse>>> listPipelines(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir) {

        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);
        Page<PipelineResponse> result = opportunityService.listPipelines(pageRequest);
        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Get pipeline by ID")
    @GetMapping("/pipelines/{id}")
    @PreAuthorize("@securityService.hasOpportunityAccess(authentication)")
    public ResponseEntity<ApiResponse<PipelineResponse>> getPipeline(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                opportunityService.getPipelineById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Create a new pipeline")
    @PostMapping("/pipelines")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<ApiResponse<PipelineResponse>> createPipeline(
            @Valid @RequestBody PipelineRequest request) {
        long start = System.currentTimeMillis();
        PipelineResponse created = opportunityService.createPipeline(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    // -------------------------------------------------------------------------

    private String requestId() {
        String rid = MDC.get("requestId");
        return rid != null ? rid : "unknown";
    }

    private UUID tenantId() {
        return TenantContext.getTenantId();
    }
}
