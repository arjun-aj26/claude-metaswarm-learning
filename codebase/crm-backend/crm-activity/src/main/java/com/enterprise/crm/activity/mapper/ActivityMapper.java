package com.enterprise.crm.activity.mapper;

import com.enterprise.crm.activity.dto.*;
import com.enterprise.crm.activity.entity.Activity;
import com.enterprise.crm.activity.entity.ActivityAttachment;
import com.enterprise.crm.activity.entity.Task;
import org.mapstruct.*;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ActivityMapper {

    ActivityResponse toResponse(Activity activity);

    @Mapping(target = "activityId", source = "activity.id")
    @Mapping(target = "downloadUrl", ignore = true)
    AttachmentResponse toAttachmentResponse(ActivityAttachment attachment);

    @Mapping(target = "id",          ignore = true)
    @Mapping(target = "completed",   ignore = true)
    @Mapping(target = "completedAt", ignore = true)
    @Mapping(target = "aiSummary",   ignore = true)
    @Mapping(target = "aiSentiment", ignore = true)
    @Mapping(target = "aiNextSteps", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    @Mapping(target = "version",     ignore = true)
    @Mapping(target = "createdAt",   ignore = true)
    @Mapping(target = "updatedAt",   ignore = true)
    @Mapping(target = "createdBy",   ignore = true)
    @Mapping(target = "updatedBy",   ignore = true)
    @Mapping(target = "deleted",     ignore = true)
    @Mapping(target = "deletedAt",   ignore = true)
    Activity toEntity(ActivityRequest request);

    @Mapping(target = "id",          ignore = true)
    @Mapping(target = "completed",   ignore = true)
    @Mapping(target = "completedAt", ignore = true)
    @Mapping(target = "aiSummary",   ignore = true)
    @Mapping(target = "aiSentiment", ignore = true)
    @Mapping(target = "aiNextSteps", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    @Mapping(target = "version",     ignore = true)
    @Mapping(target = "createdAt",   ignore = true)
    @Mapping(target = "updatedAt",   ignore = true)
    @Mapping(target = "createdBy",   ignore = true)
    @Mapping(target = "updatedBy",   ignore = true)
    @Mapping(target = "deleted",     ignore = true)
    @Mapping(target = "deletedAt",   ignore = true)
    void updateEntity(ActivityRequest request, @MappingTarget Activity activity);

    TaskResponse toTaskResponse(Task task);

    @Mapping(target = "id",          ignore = true)
    @Mapping(target = "completedAt", ignore = true)
    @Mapping(target = "version",     ignore = true)
    @Mapping(target = "createdAt",   ignore = true)
    @Mapping(target = "updatedAt",   ignore = true)
    @Mapping(target = "createdBy",   ignore = true)
    @Mapping(target = "updatedBy",   ignore = true)
    @Mapping(target = "deleted",     ignore = true)
    @Mapping(target = "deletedAt",   ignore = true)
    Task toTaskEntity(TaskRequest request);

    @Mapping(target = "id",          ignore = true)
    @Mapping(target = "completedAt", ignore = true)
    @Mapping(target = "version",     ignore = true)
    @Mapping(target = "createdAt",   ignore = true)
    @Mapping(target = "updatedAt",   ignore = true)
    @Mapping(target = "createdBy",   ignore = true)
    @Mapping(target = "updatedBy",   ignore = true)
    @Mapping(target = "deleted",     ignore = true)
    @Mapping(target = "deletedAt",   ignore = true)
    void updateTaskEntity(TaskRequest request, @MappingTarget Task task);
}
