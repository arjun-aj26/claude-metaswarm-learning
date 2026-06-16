package com.enterprise.crm.common.exception;

import java.util.UUID;

public class CrmOptimisticLockException extends CrmConflictException {

    public CrmOptimisticLockException(String resourceType, UUID id) {
        super(ErrorCodes.COMMON_OPTIMISTIC_LOCK,
              resourceType + " was modified concurrently. Please refresh and retry. id=" + id);
    }
}
