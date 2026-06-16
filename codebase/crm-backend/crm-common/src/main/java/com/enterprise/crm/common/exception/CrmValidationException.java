package com.enterprise.crm.common.exception;

import com.enterprise.crm.common.dto.ViolationDto;

import java.util.List;

public class CrmValidationException extends CrmException {

    private final List<ViolationDto> violations;

    public CrmValidationException(List<ViolationDto> violations) {
        super(ErrorCodes.COMMON_VALIDATION_FAILED, "Validation failed");
        this.violations = violations;
    }

    public CrmValidationException(String field, String code, String message) {
        super(ErrorCodes.COMMON_VALIDATION_FAILED, "Validation failed");
        this.violations = List.of(new ViolationDto(field, code, message));
    }

    public List<ViolationDto> getViolations() {
        return violations;
    }
}
