package com.enterprise.crm.common.exception;

import java.util.UUID;

public class CrmNotFoundException extends CrmException {

    public CrmNotFoundException(String resourceType, UUID id) {
        super(ErrorCodes.COMMON_NOT_FOUND,
              resourceType + " not found: " + id);
    }

    public CrmNotFoundException(String resourceType, String identifier) {
        super(ErrorCodes.COMMON_NOT_FOUND,
              resourceType + " not found: " + identifier);
    }

    public CrmNotFoundException(String errorCode, String resourceType, UUID id) {
        super(errorCode, resourceType + " not found: " + id);
    }
}
