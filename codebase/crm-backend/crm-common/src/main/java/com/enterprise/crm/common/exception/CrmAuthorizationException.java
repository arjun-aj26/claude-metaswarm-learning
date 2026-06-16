package com.enterprise.crm.common.exception;

public class CrmAuthorizationException extends CrmException {

    public CrmAuthorizationException(String action) {
        super(ErrorCodes.COMMON_ACCESS_DENIED, "Access denied: " + action);
    }

    public CrmAuthorizationException() {
        super(ErrorCodes.COMMON_ACCESS_DENIED, "Access denied");
    }
}
