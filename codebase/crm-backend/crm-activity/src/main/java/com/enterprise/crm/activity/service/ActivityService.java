package com.enterprise.crm.activity.service;

import com.enterprise.crm.activity.dto.*;
import com.enterprise.crm.activity.entity.Activity;
import com.enterprise.crm.activity.entity.Activity.RelatedEntityType;
import com.enterprise.crm.activity.entity.ActivityAttachment;
import com.enterprise.crm.activity.entity.Task;
import com.enterprise.crm.activity.entity.Task.TaskStatus;
import com.enterprise.crm.activity.mapper.ActivityMapper;
import com.enterprise.crm.activity.repository.ActivityAttachmentRepository;
import com.enterprise.crm.activity.repository.ActivityRepository;
import com.enterprise.crm.activity.repository.TaskRepository;
import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.exception.*;
import com.enterprise.crm.common.multitenancy.TenantContext;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityService {

    private final ActivityRepository           activityRepository;
    private final TaskRepository               taskRepository;
    private final ActivityAttachmentRepository attachmentRepository;
    private final ActivityMapper               mapper;
    private final S3AttachmentService          s3Service;
    private final CrmMetrics                   metrics;

    // -------------------------------------------------------------------------
    // Activity CRUD
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<ActivityResponse> listActivities(CrmPageRequest pageRequest) {
        return activityRepository.findAll(pageRequest.toSpringPageable())
                .map(this::toResponseWithAttachments);
    }

    @Transactional(readOnly = true)
    public Page<ActivityResponse> listByRelatedEntity(RelatedEntityType entityType, UUID entityId,
                                                       CrmPageRequest pageRequest) {
        return activityRepository.findByRelatedEntity(entityType, entityId, pageRequest.toSpringPageable())
                .map(this::toResponseWithAttachments);
    }

    @Transactional(readOnly = true)
    public ActivityResponse getById(UUID id) {
        return toResponseWithAttachments(findActivityOrThrow(id));
    }

    @Transactional
    public ActivityResponse create(ActivityRequest request) {
        Activity activity = mapper.toEntity(request);
        CrmPrincipal principal = currentPrincipal();
        if (activity.getOwnerUserId() == null) {
            activity.setOwnerUserId(principal.userId());
        }

        Activity saved = activityRepository.save(activity);
        metrics.recordEntityCreated("activity");
        log.info("Activity created id={} type={}", saved.getId(), saved.getActivityType());
        return toResponseWithAttachments(saved);
    }

    @Transactional
    public ActivityResponse update(UUID id, ActivityRequest request) {
        Activity activity = findActivityOrThrow(id);
        try {
            mapper.updateEntity(request, activity);
            return toResponseWithAttachments(activityRepository.save(activity));
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new CrmOptimisticLockException("Activity", id);
        }
    }

    @Transactional
    public ActivityResponse complete(UUID id) {
        Activity activity = findActivityOrThrow(id);
        if (activity.isCompleted()) {
            throw new CrmBusinessException(ErrorCodes.ACT_ALREADY_COMPLETED, "Activity already completed");
        }
        activity.setCompleted(true);
        activity.setCompletedAt(Instant.now());
        return toResponseWithAttachments(activityRepository.save(activity));
    }

    @Transactional
    public void delete(UUID id) {
        Activity activity = findActivityOrThrow(id);
        activity.softDelete(currentPrincipal().userId());
        activityRepository.save(activity);
    }

    // -------------------------------------------------------------------------
    // Attachment management
    // -------------------------------------------------------------------------

    @Transactional
    public AttachmentResponse uploadAttachment(UUID activityId, MultipartFile file) {
        Activity activity = findActivityOrThrow(activityId);
        UUID tenantId = TenantContext.getTenantId();

        S3AttachmentService.UploadResult result = s3Service.upload(file, activityId, tenantId);

        ActivityAttachment attachment = new ActivityAttachment();
        attachment.setActivity(activity);
        attachment.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment");
        attachment.setContentType(file.getContentType());
        attachment.setFileSizeBytes(file.getSize());
        attachment.setS3Bucket(result.bucket());
        attachment.setS3Key(result.key());
        attachment.setS3Etag(result.etag());

        ActivityAttachment saved = attachmentRepository.save(attachment);
        log.info("Attachment uploaded activityId={} key={}", activityId, result.key());

        AttachmentResponse resp = mapper.toAttachmentResponse(saved);
        resp.setDownloadUrl(s3Service.generatePresignedUrl(saved.getS3Key()));
        return resp;
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> listAttachments(UUID activityId) {
        findActivityOrThrow(activityId); // validate exists
        return attachmentRepository.findByActivityId(activityId).stream()
                .map(a -> {
                    AttachmentResponse r = mapper.toAttachmentResponse(a);
                    r.setDownloadUrl(s3Service.generatePresignedUrl(a.getS3Key()));
                    return r;
                })
                .toList();
    }

    @Transactional
    public void deleteAttachment(UUID activityId, UUID attachmentId) {
        findActivityOrThrow(activityId);
        ActivityAttachment attachment = attachmentRepository.findByIdNotDeleted(attachmentId)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.ACT_ATTACHMENT_NOT_FOUND, "Attachment", attachmentId));
        s3Service.delete(attachment.getS3Key());
        attachment.softDelete(currentPrincipal().userId());
        attachmentRepository.save(attachment);
    }

    // -------------------------------------------------------------------------
    // Task CRUD
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<TaskResponse> listTasks(CrmPageRequest pageRequest) {
        return taskRepository.findAll(pageRequest.toSpringPageable())
                .map(mapper::toTaskResponse);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(UUID id) {
        return mapper.toTaskResponse(findTaskOrThrow(id));
    }

    @Transactional
    public TaskResponse createTask(TaskRequest request) {
        Task task = mapper.toTaskEntity(request);
        CrmPrincipal principal = currentPrincipal();
        if (task.getOwnerUserId() == null) task.setOwnerUserId(principal.userId());
        if (task.getAssignedToUserId() == null) task.setAssignedToUserId(principal.userId());

        Task saved = taskRepository.save(task);
        metrics.recordEntityCreated("task");
        return mapper.toTaskResponse(saved);
    }

    @Transactional
    public TaskResponse updateTask(UUID id, TaskRequest request) {
        Task task = findTaskOrThrow(id);
        try {
            mapper.updateTaskEntity(request, task);
            return mapper.toTaskResponse(taskRepository.save(task));
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new CrmOptimisticLockException("Task", id);
        }
    }

    @Transactional
    public TaskResponse completeTask(UUID id) {
        Task task = findTaskOrThrow(id);
        if (task.getStatus() == TaskStatus.COMPLETED) {
            throw new CrmBusinessException(ErrorCodes.TASK_ALREADY_COMPLETED, "Task already completed");
        }
        task.setStatus(TaskStatus.COMPLETED);
        task.setCompletedAt(Instant.now());
        return mapper.toTaskResponse(taskRepository.save(task));
    }

    @Transactional
    public void deleteTask(UUID id) {
        Task task = findTaskOrThrow(id);
        task.softDelete(currentPrincipal().userId());
        taskRepository.save(task);
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private Activity findActivityOrThrow(UUID id) {
        return activityRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.ACT_NOT_FOUND, "Activity", id));
    }

    private Task findTaskOrThrow(UUID id) {
        return taskRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.TASK_NOT_FOUND, "Task", id));
    }

    private CrmPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CrmPrincipal p)) {
            throw new CrmAuthenticationException("Not authenticated");
        }
        return p;
    }

    private ActivityResponse toResponseWithAttachments(Activity activity) {
        ActivityResponse resp = mapper.toResponse(activity);
        if (resp.getAttachments() == null || resp.getAttachments().isEmpty()) {
            List<AttachmentResponse> attachments = attachmentRepository
                    .findByActivityId(activity.getId()).stream()
                    .map(a -> {
                        AttachmentResponse r = mapper.toAttachmentResponse(a);
                        r.setDownloadUrl(s3Service.generatePresignedUrl(a.getS3Key()));
                        return r;
                    })
                    .toList();
            resp.setAttachments(attachments);
        }
        return resp;
    }
}
