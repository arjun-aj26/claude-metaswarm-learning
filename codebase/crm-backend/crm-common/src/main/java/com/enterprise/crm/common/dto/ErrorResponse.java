package com.enterprise.crm.common.dto;

import java.time.Instant;
import java.util.List;

public record ErrorResponse(
        String      status,
        ErrorDetail error
) {
    public static ErrorResponse of(String code, String message, String traceId) {
        return new ErrorResponse("error",
                new ErrorDetail(code, message, null, null, Instant.now(), traceId, null));
    }

    public static ErrorResponse withField(String code, String message, String field, String traceId) {
        return new ErrorResponse("error",
                new ErrorDetail(code, message, null, field, Instant.now(), traceId, null));
    }

    public static ErrorResponse withViolations(String code, String message, List<ViolationDto> violations, String traceId) {
        return new ErrorResponse("error",
                new ErrorDetail(code, message, null, null, Instant.now(), traceId, violations));
    }
}
