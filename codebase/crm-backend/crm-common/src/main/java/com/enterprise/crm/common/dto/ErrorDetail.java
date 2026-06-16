package com.enterprise.crm.common.dto;

import java.time.Instant;
import java.util.List;

public record ErrorDetail(
        String           code,
        String           message,
        String           details,
        String           field,
        Instant          timestamp,
        String           traceId,
        List<ViolationDto> violations
) {}
