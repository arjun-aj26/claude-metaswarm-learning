package com.enterprise.crm.account.mapper;

import com.enterprise.crm.account.dto.ContactRequest;
import com.enterprise.crm.account.dto.ContactResponse;
import com.enterprise.crm.account.entity.Contact;
import org.mapstruct.*;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ContactMapper {

    @Mapping(target = "fullName", expression = "java(contact.getFullName())")
    ContactResponse toResponse(Contact contact);

    @Mapping(target = "id",        ignore = true)
    @Mapping(target = "emailHash", ignore = true)
    @Mapping(target = "version",   ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deleted",   ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    Contact toEntity(ContactRequest request);

    @Mapping(target = "id",        ignore = true)
    @Mapping(target = "emailHash", ignore = true)
    @Mapping(target = "version",   ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deleted",   ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntity(ContactRequest request, @MappingTarget Contact entity);
}
