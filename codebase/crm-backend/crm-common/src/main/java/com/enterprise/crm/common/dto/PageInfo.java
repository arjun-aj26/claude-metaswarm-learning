package com.enterprise.crm.common.dto;

import org.springframework.data.domain.Page;

public record PageInfo(
        int     page,
        int     pageSize,
        int     totalPages,
        long    totalElements,
        boolean hasNext,
        boolean hasPrevious
) {
    public static PageInfo of(Page<?> page) {
        return new PageInfo(
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalPages(),
                page.getTotalElements(),
                page.hasNext(),
                page.hasPrevious()
        );
    }
}
