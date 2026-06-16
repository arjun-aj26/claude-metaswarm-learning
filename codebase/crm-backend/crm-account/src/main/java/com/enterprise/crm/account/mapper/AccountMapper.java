package com.enterprise.crm.account.mapper;

import com.enterprise.crm.account.dto.AccountRequest;
import com.enterprise.crm.account.dto.AccountResponse;
import com.enterprise.crm.account.entity.Account;
import org.mapstruct.*;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface AccountMapper {

    AccountResponse toResponse(Account account);

    @Mapping(target = "id",            ignore = true)
    @Mapping(target = "accountNumber", ignore = true)
    @Mapping(target = "version",       ignore = true)
    @Mapping(target = "createdAt",     ignore = true)
    @Mapping(target = "updatedAt",     ignore = true)
    @Mapping(target = "createdBy",     ignore = true)
    @Mapping(target = "updatedBy",     ignore = true)
    @Mapping(target = "deleted",       ignore = true)
    @Mapping(target = "deletedAt",     ignore = true)
    Account toEntity(AccountRequest request);

    @Mapping(target = "id",            ignore = true)
    @Mapping(target = "accountNumber", ignore = true)
    @Mapping(target = "version",       ignore = true)
    @Mapping(target = "createdAt",     ignore = true)
    @Mapping(target = "updatedAt",     ignore = true)
    @Mapping(target = "createdBy",     ignore = true)
    @Mapping(target = "updatedBy",     ignore = true)
    @Mapping(target = "deleted",       ignore = true)
    @Mapping(target = "deletedAt",     ignore = true)
    void updateEntity(AccountRequest request, @MappingTarget Account entity);
}
