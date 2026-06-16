package com.enterprise.crm.lead.controller;

import com.enterprise.crm.common.dto.ApiResponse;
import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.multitenancy.TenantContext;
import com.enterprise.crm.common.ratelimit.RateLimit;
import com.enterprise.crm.lead.dto.LeadConvertRequest;
import com.enterprise.crm.lead.dto.LeadRequest;
import com.enterprise.crm.lead.dto.LeadResponse;
import com.enterprise.crm.lead.entity.Lead.LeadStatus;
import com.enterprise.crm.lead.service.LeadService;
import com.enterprise.crm.lead.service.LeadScoringService;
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

import java.util.UUID;

@Tag(name = "Leads", description = "Lead lifecycle management and conversion")
@RestController
@RequestMapping("/api/v1/leads")
@RateLimit(endpointGroup = "DEFAULT")
@RequiredArgsConstructor
public class LeadController {

    private final LeadService        leadService;
    private final LeadScoringService leadScoringService;

    @Operation(summary = "List leads with pagination and optional status filter")
    @GetMapping
    @PreAuthorize("@securityService.hasLeadAccess(authentication)")
    public ResponseEntity<ApiResponse<java.util.List<LeadResponse>>> listLeads(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            @RequestParam(required = false) LeadStatus status) {

        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);
        Page<LeadResponse> result = status != null
                ? leadService.listByStatus(status, pageRequest)
                : leadService.listLeads(pageRequest);

        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Get lead by ID")
    @GetMapping("/{id}")
    @PreAuthorize("@securityService.hasLeadAccess(authentication)")
    public ResponseEntity<ApiResponse<LeadResponse>> getLead(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                leadService.getById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Create a new lead")
    @PostMapping
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.canWriteLead(authentication)")
    public ResponseEntity<ApiResponse<LeadResponse>> createLead(
            @Valid @RequestBody LeadRequest request) {
        long start = System.currentTimeMillis();
        LeadResponse created = leadService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @Operation(summary = "Update a lead")
    @PutMapping("/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.canWriteLead(authentication)")
    public ResponseEntity<ApiResponse<LeadResponse>> updateLead(
            @PathVariable UUID id,
            @Valid @RequestBody LeadRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                leadService.update(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Patch lead status")
    @PatchMapping("/{id}/status")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.canWriteLead(authentication)")
    public ResponseEntity<ApiResponse<LeadResponse>> updateStatus(
            @PathVariable UUID id,
            @RequestParam LeadStatus status) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                leadService.updateStatus(id, status), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Convert lead to Account and/or Contact")
    @PostMapping("/{id}/convert")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.canWriteLead(authentication)")
    public ResponseEntity<ApiResponse<LeadResponse>> convertLead(
            @PathVariable UUID id,
            @Valid @RequestBody LeadConvertRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                leadService.convert(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Reassign lead owner")
    @PatchMapping("/{id}/owner")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.canWriteLead(authentication)")
    public ResponseEntity<ApiResponse<LeadResponse>> assignOwner(
            @PathVariable UUID id,
            @RequestParam UUID ownerUserId) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                leadService.assignOwner(id, ownerUserId), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Trigger lead re-scoring (admin/manager only)")
    @PostMapping("/{id}/score")
    @RateLimit(endpointGroup = "LEAD_SCORE")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<Void> triggerScoring(@PathVariable UUID id) {
        leadScoringService.scheduleScoring(id);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Delete (soft) a lead")
    @DeleteMapping("/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.canWriteLead(authentication)")
    public ResponseEntity<Void> deleteLead(@PathVariable UUID id) {
        leadService.delete(id);
        return ResponseEntity.noContent().build();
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
