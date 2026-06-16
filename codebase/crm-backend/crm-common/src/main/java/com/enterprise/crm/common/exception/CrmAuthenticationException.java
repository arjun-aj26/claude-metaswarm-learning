package com.enterprise.crm.common.exception;

public class CrmAuthenticationException extends CrmException {

    public CrmAuthenticationException(String reason) {
        super(ErrorCodes.COMMON_UNAUTHORIZED, "Authentication required: " + reason);
    }

    public CrmAuthenticationException() {
        super(ErrorCodes.COMMON_UNAUTHORIZED, "Authentication required");
    }
}
