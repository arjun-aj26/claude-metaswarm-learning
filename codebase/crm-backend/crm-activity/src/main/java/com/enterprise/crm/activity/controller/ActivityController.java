package com.enterprise.crm.activity.controller;

import com.enterprise.crm.activity.dto.*;
import com.enterprise.crm.activity.entity.Activity.RelatedEntityType;
import com.enterprise.crm.activity.service.ActivityService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Tag(name = "Activities", description = "Activity and task management")
@RestController
@RequestMapping("/api/v1/activities")
@RateLimit(endpointGroup = "DEFAULT")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    // -------------------------------------------------------------------------
    // Activity CRUD
    // -------------------------------------------------------------------------

    @Operation(summary = "List activities")
    @GetMapping
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<List<ActivityResponse>>> listActivities(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "activityDate") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            @RequestParam(required = false) RelatedEntityType entityType,
            @RequestParam(required = false) UUID entityId) {

        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);

        Page<ActivityResponse> result = (entityType != null && entityId != null)
                ? activityService.listByRelatedEntity(entityType, entityId, pageRequest)
                : activityService.listActivities(pageRequest);

        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Get activity by ID")
    @GetMapping("/{id}")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<ActivityResponse>> getActivity(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.getById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Log a new activity")
    @PostMapping
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<ActivityResponse>> createActivity(
            @Valid @RequestBody ActivityRequest request) {
        long start = System.currentTimeMillis();
        ActivityResponse created = activityService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @Operation(summary = "Update an activity")
    @PutMapping("/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<ActivityResponse>> updateActivity(
            @PathVariable UUID id,
            @Valid @RequestBody ActivityRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.update(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Mark activity as completed")
    @PostMapping("/{id}/complete")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<ActivityResponse>> completeActivity(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.complete(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Delete (soft) an activity")
    @DeleteMapping("/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<Void> deleteActivity(@PathVariable UUID id) {
        activityService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // Attachment management
    // -------------------------------------------------------------------------

    @Operation(summary = "List attachments for an activity")
    @GetMapping("/{id}/attachments")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<List<AttachmentResponse>>> listAttachments(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.listAttachments(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Upload an attachment to an activity")
    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<AttachmentResponse>> uploadAttachment(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file) {
        long start = System.currentTimeMillis();
        AttachmentResponse uploaded = activityService.uploadAttachment(id, file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(uploaded, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @Operation(summary = "Delete an attachment")
    @DeleteMapping("/{id}/attachments/{attachmentId}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<Void> deleteAttachment(
            @PathVariable UUID id,
            @PathVariable UUID attachmentId) {
        activityService.deleteAttachment(id, attachmentId);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // Task CRUD
    // -------------------------------------------------------------------------

    @Operation(summary = "List tasks")
    @GetMapping("/tasks")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<List<TaskResponse>>> listTasks(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(defaultValue = "dueDate") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir) {
        long start = System.currentTimeMillis();
        CrmPageRequest pageRequest = new CrmPageRequest(page, pageSize, sortBy, sortDir);
        Page<TaskResponse> result = activityService.listTasks(pageRequest);
        return ResponseEntity.ok(ApiResponse.successPaged(result, requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Get task by ID")
    @GetMapping("/tasks/{id}")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<TaskResponse>> getTask(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.getTaskById(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Create a task")
    @PostMapping("/tasks")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<TaskResponse>> createTask(
            @Valid @RequestBody TaskRequest request) {
        long start = System.currentTimeMillis();
        TaskResponse created = activityService.createTask(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, requestId(), tenantId(),
                        System.currentTimeMillis() - start));
    }

    @Operation(summary = "Update a task")
    @PutMapping("/tasks/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<TaskResponse>> updateTask(
            @PathVariable UUID id,
            @Valid @RequestBody TaskRequest request) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.updateTask(id, request), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Mark task as completed")
    @PostMapping("/tasks/{id}/complete")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<ApiResponse<TaskResponse>> completeTask(@PathVariable UUID id) {
        long start = System.currentTimeMillis();
        return ResponseEntity.ok(ApiResponse.success(
                activityService.completeTask(id), requestId(), tenantId(),
                System.currentTimeMillis() - start));
    }

    @Operation(summary = "Delete (soft) a task")
    @DeleteMapping("/tasks/{id}")
    @RateLimit(endpointGroup = "WRITE")
    @PreAuthorize("@securityService.hasActivityAccess(authentication)")
    public ResponseEntity<Void> deleteTask(@PathVariable UUID id) {
        activityService.deleteTask(id);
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
