package com.enterprise.crm.activity.service;

import com.enterprise.crm.activity.dto.ActivityRequest;
import com.enterprise.crm.activity.dto.ActivityResponse;
import com.enterprise.crm.activity.dto.TaskRequest;
import com.enterprise.crm.activity.dto.TaskResponse;
import com.enterprise.crm.activity.entity.Activity;
import com.enterprise.crm.activity.entity.Activity.ActivityType;
import com.enterprise.crm.activity.entity.Task;
import com.enterprise.crm.activity.entity.Task.TaskStatus;
import com.enterprise.crm.activity.mapper.ActivityMapper;
import com.enterprise.crm.activity.repository.ActivityAttachmentRepository;
import com.enterprise.crm.activity.repository.ActivityRepository;
import com.enterprise.crm.activity.repository.TaskRepository;
import com.enterprise.crm.common.exception.CrmBusinessException;
import com.enterprise.crm.common.exception.CrmNotFoundException;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

    @Mock ActivityRepository           activityRepository;
    @Mock TaskRepository               taskRepository;
    @Mock ActivityAttachmentRepository attachmentRepository;
    @Mock ActivityMapper               mapper;
    @Mock S3AttachmentService          s3Service;
    @Mock CrmMetrics                   metrics;

    @InjectMocks ActivityService activityService;

    private static final UUID ACT_ID    = UUID.randomUUID();
    private static final UUID TASK_ID   = UUID.randomUUID();
    private static final UUID USER_ID   = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();

    @BeforeEach
    void setUpSecurityContext() {
        CrmPrincipal principal = new CrmPrincipal(
                USER_ID, TENANT_ID, "slug", "user@example.com",
                Set.of("SALES_REP"), Set.of("ACT_WRITE"), "STANDARD");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    // -------------------------------------------------------------------------
    // Activity getById
    // -------------------------------------------------------------------------

    @Nested
    class GetById {

        @Test
        void returnsResponse_whenActivityExists() {
            Activity activity = buildActivity();
            ActivityResponse resp = new ActivityResponse();

            when(activityRepository.findByIdNotDeleted(ACT_ID)).thenReturn(Optional.of(activity));
            when(mapper.toResponse(activity)).thenReturn(resp);
            when(attachmentRepository.findByActivityId(ACT_ID)).thenReturn(List.of());

            assertThat(activityService.getById(ACT_ID)).isSameAs(resp);
        }

        @Test
        void throwsNotFound_whenMissing() {
            when(activityRepository.findByIdNotDeleted(ACT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> activityService.getById(ACT_ID))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // Activity create
    // -------------------------------------------------------------------------

    @Nested
    class Create {

        @Test
        void createsActivity_andRecordsMetric() {
            ActivityRequest req = new ActivityRequest();
            req.setActivityType(ActivityType.CALL);
            req.setSubject("Discovery call");

            Activity activity = buildActivity();
            ActivityResponse resp = new ActivityResponse();

            when(mapper.toEntity(req)).thenReturn(activity);
            when(activityRepository.save(activity)).thenReturn(activity);
            when(mapper.toResponse(activity)).thenReturn(resp);
            when(attachmentRepository.findByActivityId(ACT_ID)).thenReturn(List.of());

            assertThat(activityService.create(req)).isSameAs(resp);
            verify(metrics).recordEntityCreated("activity");
        }
    }

    // -------------------------------------------------------------------------
    // Activity complete
    // -------------------------------------------------------------------------

    @Nested
    class Complete {

        @Test
        void completesActivity() {
            Activity activity = buildActivity();
            ActivityResponse resp = new ActivityResponse();

            when(activityRepository.findByIdNotDeleted(ACT_ID)).thenReturn(Optional.of(activity));
            when(activityRepository.save(activity)).thenReturn(activity);
            when(mapper.toResponse(activity)).thenReturn(resp);
            when(attachmentRepository.findByActivityId(ACT_ID)).thenReturn(List.of());

            activityService.complete(ACT_ID);

            assertThat(activity.isCompleted()).isTrue();
            assertThat(activity.getCompletedAt()).isNotNull();
        }

        @Test
        void throwsBusiness_whenAlreadyCompleted() {
            Activity activity = buildActivity();
            activity.setCompleted(true);
            when(activityRepository.findByIdNotDeleted(ACT_ID)).thenReturn(Optional.of(activity));

            assertThatThrownBy(() -> activityService.complete(ACT_ID))
                    .isInstanceOf(CrmBusinessException.class);
        }
    }

    // -------------------------------------------------------------------------
    // Task create & complete
    // -------------------------------------------------------------------------

    @Nested
    class TaskTests {

        @Test
        void createsTask_andRecordsMetric() {
            TaskRequest req = new TaskRequest();
            req.setTitle("Follow up");

            Task task = buildTask();
            TaskResponse resp = new TaskResponse();

            when(mapper.toTaskEntity(req)).thenReturn(task);
            when(taskRepository.save(task)).thenReturn(task);
            when(mapper.toTaskResponse(task)).thenReturn(resp);

            assertThat(activityService.createTask(req)).isSameAs(resp);
            verify(metrics).recordEntityCreated("task");
        }

        @Test
        void completesTask() {
            Task task = buildTask();
            TaskResponse resp = new TaskResponse();

            when(taskRepository.findByIdNotDeleted(TASK_ID)).thenReturn(Optional.of(task));
            when(taskRepository.save(task)).thenReturn(task);
            when(mapper.toTaskResponse(task)).thenReturn(resp);

            activityService.completeTask(TASK_ID);

            assertThat(task.getStatus()).isEqualTo(TaskStatus.COMPLETED);
            assertThat(task.getCompletedAt()).isNotNull();
        }

        @Test
        void throwsBusiness_whenTaskAlreadyCompleted() {
            Task task = buildTask();
            task.setStatus(TaskStatus.COMPLETED);
            when(taskRepository.findByIdNotDeleted(TASK_ID)).thenReturn(Optional.of(task));

            assertThatThrownBy(() -> activityService.completeTask(TASK_ID))
                    .isInstanceOf(CrmBusinessException.class);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Activity buildActivity() {
        Activity a = new Activity();
        a.setId(ACT_ID);
        a.setActivityType(ActivityType.CALL);
        a.setSubject("Discovery call");
        a.setOwnerUserId(USER_ID);
        return a;
    }

    private Task buildTask() {
        Task t = new Task();
        t.setId(TASK_ID);
        t.setTitle("Follow up");
        t.setStatus(TaskStatus.OPEN);
        t.setOwnerUserId(USER_ID);
        return t;
    }
}
