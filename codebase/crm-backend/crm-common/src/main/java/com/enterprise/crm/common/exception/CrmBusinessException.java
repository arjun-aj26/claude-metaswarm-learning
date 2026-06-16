package com.enterprise.crm.common.exception;

public class CrmBusinessException extends CrmException {

    public CrmBusinessException(String errorCode, String message) {
        super(errorCode, message);
    }

    public CrmBusinessException(String message) {
        super(ErrorCodes.COMMON_BUSINESS_RULE, message);
    }
}
