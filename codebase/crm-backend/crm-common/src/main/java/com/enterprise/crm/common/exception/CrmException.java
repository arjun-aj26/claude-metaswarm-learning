package com.enterprise.crm.common.exception;

import java.util.Collections;
import java.util.Map;

public abstract class CrmException extends RuntimeException {

    private final String errorCode;
    private final String userMessage;
    private final Map<String, Object> context;

    protected CrmException(String errorCode, String userMessage) {
        super(userMessage);
        this.errorCode   = errorCode;
        this.userMessage = userMessage;
        this.context     = Collections.emptyMap();
    }

    protected CrmException(String errorCode, String userMessage, Map<String, Object> context) {
        super(userMessage);
        this.errorCode   = errorCode;
        this.userMessage = userMessage;
        this.context     = context != null ? context : Collections.emptyMap();
    }

    protected CrmException(String errorCode, String userMessage, Throwable cause) {
        super(userMessage, cause);
        this.errorCode   = errorCode;
        this.userMessage = userMessage;
        this.context     = Collections.emptyMap();
    }

    public String getErrorCode()   { return errorCode; }
    public String getUserMessage() { return userMessage; }
    public Map<String, Object> getContext() { return context; }
}
