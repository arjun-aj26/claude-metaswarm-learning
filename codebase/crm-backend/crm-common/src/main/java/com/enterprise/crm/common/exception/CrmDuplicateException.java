package com.enterprise.crm.common.exception;

public class CrmDuplicateException extends CrmConflictException {

    public CrmDuplicateException(String resourceType, String field, String value) {
        super(ErrorCodes.COMMON_DUPLICATE,
              resourceType + " already exists with " + field + "=" + value);
    }
}
