package com.enterprise.crm.lead.mapper;

import com.enterprise.crm.lead.dto.LeadRequest;
import com.enterprise.crm.lead.dto.LeadResponse;
import com.enterprise.crm.lead.entity.Lead;
import org.mapstruct.*;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface LeadMapper {

    @Mapping(target = "fullName", expression = "java(lead.getFullName())")
    LeadResponse toResponse(Lead lead);

    @Mapping(target = "id",             ignore = true)
    @Mapping(target = "emailHash",      ignore = true)
    @Mapping(target = "score",          ignore = true)
    @Mapping(target = "scoreBreakdown", ignore = true)
    @Mapping(target = "scoreUpdatedAt", ignore = true)
    @Mapping(target = "converted",      ignore = true)
    @Mapping(target = "convertedAt",    ignore = true)
    @Mapping(target = "convertedAccountId", ignore = true)
    @Mapping(target = "convertedContactId", ignore = true)
    @Mapping(target = "convertedBy",    ignore = true)
    @Mapping(target = "lastContactedAt", ignore = true)
    @Mapping(target = "version",        ignore = true)
    @Mapping(target = "createdAt",      ignore = true)
    @Mapping(target = "updatedAt",      ignore = true)
    @Mapping(target = "createdBy",      ignore = true)
    @Mapping(target = "updatedBy",      ignore = true)
    @Mapping(target = "deleted",        ignore = true)
    @Mapping(target = "deletedAt",      ignore = true)
    Lead toEntity(LeadRequest request);

    @Mapping(target = "id",             ignore = true)
    @Mapping(target = "emailHash",      ignore = true)
    @Mapping(target = "score",          ignore = true)
    @Mapping(target = "scoreBreakdown", ignore = true)
    @Mapping(target = "scoreUpdatedAt", ignore = true)
    @Mapping(target = "converted",      ignore = true)
    @Mapping(target = "convertedAt",    ignore = true)
    @Mapping(target = "convertedAccountId", ignore = true)
    @Mapping(target = "convertedContactId", ignore = true)
    @Mapping(target = "convertedBy",    ignore = true)
    @Mapping(target = "lastContactedAt", ignore = true)
    @Mapping(target = "version",        ignore = true)
    @Mapping(target = "createdAt",      ignore = true)
    @Mapping(target = "updatedAt",      ignore = true)
    @Mapping(target = "createdBy",      ignore = true)
    @Mapping(target = "updatedBy",      ignore = true)
    @Mapping(target = "deleted",        ignore = true)
    @Mapping(target = "deletedAt",      ignore = true)
    void updateEntity(LeadRequest request, @MappingTarget Lead lead);
}
