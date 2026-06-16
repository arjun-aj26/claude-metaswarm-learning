package com.enterprise.crm.common.exception;

public class CrmConflictException extends CrmException {

    public CrmConflictException(String errorCode, String message) {
        super(errorCode, message);
    }

    public CrmConflictException(String message) {
        super(ErrorCodes.COMMON_CONFLICT, message);
    }
}
