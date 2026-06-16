package com.enterprise.crm.account.controller;

import com.enterprise.crm.account.dto.AccountRequest;
import com.enterprise.crm.account.dto.AccountResponse;
import com.enterprise.crm.account.service.AccountService;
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
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
@Tag(name = "Accounts", description = "Account management endpoints")
@RateLimit(endpointGroup = "DEFAULT")
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    @Operation(summary = "List accounts")
    @PreAuthorize("hasPermission('ACCOUNT_READ', 'resource')")
    public ResponseEntity<ApiResponse<List<AccountResponse>>> list(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);
        Page<AccountResponse> result = accountService.listAccounts(pageRequest);

        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get account by ID")
    @PreAuthorize("@securityService.hasAccountAccess(authentication, #id)")
    public ResponseEntity<ApiResponse<AccountResponse>> getById(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                accountService.getById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create account")
    @PreAuthorize("@securityService.canWriteAccount(authentication)")
    @RateLimit(endpointGroup = "WRITE")
    public ResponseEntity<ApiResponse<AccountResponse>> create(
            @Valid @RequestBody AccountRequest request,
            Authentication auth) {
        long start = System.currentTimeMillis();
        AccountResponse created = accountService.create(request, auth);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update account")
    @PreAuthorize("@securityService.canWriteAccount(authentication)")
    @RateLimit(endpointGroup = "WRITE")
    public ResponseEntity<ApiResponse<AccountResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AccountRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                accountService.update(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete account (soft delete)")
    @PreAuthorize("@securityService.canWriteAccount(authentication)")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication auth) {
        accountService.delete(id, auth);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/owner")
    @Operation(summary = "Transfer account ownership")
    @PreAuthorize("@securityService.canWriteAccount(authentication)")
    public ResponseEntity<ApiResponse<AccountResponse>> transferOwner(
            @PathVariable UUID id,
            @RequestParam UUID newOwnerId) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                accountService.transferOwnership(id, newOwnerId), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    private String requestId() {
        String rid = MDC.get("requestId");
        return rid != null ? rid : "unknown";
    }

    private UUID tenantId() {
        return TenantContext.getTenantId();
    }
}
