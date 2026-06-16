package com.enterprise.crm.activity.repository;

import com.enterprise.crm.activity.entity.Task;
import com.enterprise.crm.activity.entity.Task.TaskStatus;
import com.enterprise.crm.common.persistence.SoftDeleteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
public interface TaskRepository extends SoftDeleteRepository<Task> {

    @Query("SELECT t FROM Task t WHERE t.deleted = false AND t.assignedToUserId = :userId")
    Page<Task> findByAssignee(UUID userId, Pageable pageable);

    @Query("SELECT t FROM Task t WHERE t.deleted = false AND t.status = :status")
    Page<Task> findByStatus(TaskStatus status, Pageable pageable);

    @Query("SELECT t FROM Task t WHERE t.deleted = false AND t.dueDate < :now AND t.status NOT IN ('COMPLETED','CANCELLED')")
    Page<Task> findOverdue(Instant now, Pageable pageable);

    @Query("SELECT t FROM Task t WHERE t.deleted = false AND t.parentTaskId = :parentId")
    Page<Task> findSubtasks(UUID parentId, Pageable pageable);
}
