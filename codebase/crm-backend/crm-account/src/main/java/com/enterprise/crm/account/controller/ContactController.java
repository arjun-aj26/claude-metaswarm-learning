package com.enterprise.crm.account.controller;

import com.enterprise.crm.account.dto.ContactRequest;
import com.enterprise.crm.account.dto.ContactResponse;
import com.enterprise.crm.account.service.ContactService;
import com.enterprise.crm.common.dto.ApiResponse;
import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.multitenancy.TenantContext;
import com.enterprise.crm.common.ratelimit.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Contacts", description = "Contact management endpoints")
@RateLimit(endpointGroup = "DEFAULT")
public class ContactController {

    private final ContactService contactService;

    @GetMapping("/accounts/{accountId}/contacts")
    @Operation(summary = "List contacts for an account")
    @PreAuthorize("@securityService.hasAccountAccess(authentication, #accountId)")
    public ResponseEntity<ApiResponse<List<ContactResponse>>> listByAccount(
            @PathVariable UUID accountId,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize) {
        long start = System.currentTimeMillis();
        Page<ContactResponse> result = contactService.listByAccount(accountId,
                new CrmPageRequest(page, pageSize, "createdAt", "DESC"));
        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @GetMapping("/contacts/{id}")
    @Operation(summary = "Get contact by ID")
    @PreAuthorize("@securityService.hasContactAccess(authentication, #id)")
    public ResponseEntity<ApiResponse<ContactResponse>> getById(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                contactService.getById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @PostMapping("/contacts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create contact")
    @PreAuthorize("hasPermission('CONTACT_WRITE', 'resource')")
    @RateLimit(endpointGroup = "WRITE")
    public ResponseEntity<ApiResponse<ContactResponse>> create(
            @Valid @RequestBody ContactRequest request,
            Authentication auth) {
        long start = System.currentTimeMillis();
        ContactResponse created = contactService.create(request, auth);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @PutMapping("/contacts/{id}")
    @Operation(summary = "Update contact")
    @PreAuthorize("hasPermission('CONTACT_WRITE', 'resource')")
    @RateLimit(endpointGroup = "WRITE")
    public ResponseEntity<ApiResponse<ContactResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody ContactRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                contactService.update(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @DeleteMapping("/contacts/{id}")
    @Operation(summary = "Delete contact (soft delete)")
    @PreAuthorize("hasPermission('CONTACT_WRITE', 'resource')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication auth) {
        contactService.delete(id, auth);
        return ResponseEntity.noContent().build();
    }

    private String requestId() {
        String rid = MDC.get("requestId");
        return rid != null ? rid : "unknown";
    }

    private UUID tenantId() {
        return TenantContext.getTenantId();
    }
}
