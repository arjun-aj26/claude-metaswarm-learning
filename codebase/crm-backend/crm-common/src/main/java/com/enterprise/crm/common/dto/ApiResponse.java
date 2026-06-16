package com.enterprise.crm.common.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.UUID;

public record ApiResponse<T>(
        String  status,
        T       data,
        ApiMeta meta
) {
    public static <T> ApiResponse<T> success(T data, String requestId, UUID tenantId, long processingMs) {
        return new ApiResponse<>("success", data, ApiMeta.of(requestId, tenantId, processingMs));
    }

    public static <T> ApiResponse<List<T>> successPaged(Page<T> page,
                                                         String requestId,
                                                         UUID tenantId,
                                                         long processingMs) {
        return new ApiResponse<>(
                "success",
                page.getContent(),
                ApiMeta.ofPaged(requestId, tenantId, processingMs, PageInfo.of(page))
        );
    }
}
