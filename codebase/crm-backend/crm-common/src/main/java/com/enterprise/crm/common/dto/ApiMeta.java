package com.enterprise.crm.common.dto;

import java.time.Instant;
import java.util.UUID;

public record ApiMeta(
        String   requestId,
        Instant  timestamp,
        String   apiVersion,
        UUID     tenantId,
        long     processingMs,
        PageInfo pagination
) {
    public static ApiMeta of(String requestId, UUID tenantId, long processingMs) {
        return new ApiMeta(requestId, Instant.now(), "v1", tenantId, processingMs, null);
    }

    public static ApiMeta ofPaged(String requestId, UUID tenantId, long processingMs, PageInfo pagination) {
        return new ApiMeta(requestId, Instant.now(), "v1", tenantId, processingMs, pagination);
    }
}
