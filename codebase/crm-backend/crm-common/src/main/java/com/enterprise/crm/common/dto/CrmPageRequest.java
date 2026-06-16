package com.enterprise.crm.common.dto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record CrmPageRequest(
        int    page,
        int    pageSize,
        String sortBy,
        String sortDir
) {
    private static final int DEFAULT_PAGE      = 1;
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE     = 200;

    public CrmPageRequest {
        if (page < 1)         page     = DEFAULT_PAGE;
        if (pageSize < 1)     pageSize = DEFAULT_PAGE_SIZE;
        if (pageSize > MAX_PAGE_SIZE) pageSize = MAX_PAGE_SIZE;
        if (sortBy == null || sortBy.isBlank())  sortBy  = "createdAt";
        if (sortDir == null || sortDir.isBlank()) sortDir = "DESC";
    }

    public static CrmPageRequest defaults() {
        return new CrmPageRequest(DEFAULT_PAGE, DEFAULT_PAGE_SIZE, "createdAt", "DESC");
    }

    public Pageable toSpringPageable() {
        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir)
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(page - 1, pageSize, Sort.by(direction, sortBy));
    }
}
