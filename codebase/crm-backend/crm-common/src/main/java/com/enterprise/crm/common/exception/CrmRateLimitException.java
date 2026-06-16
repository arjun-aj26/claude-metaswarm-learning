package com.enterprise.crm.common.exception;

public class CrmRateLimitException extends CrmException {

    private final long retryAfterSeconds;

    public CrmRateLimitException(long retryAfterSeconds) {
        super(ErrorCodes.COMMON_RATE_LIMIT_EXCEEDED,
              "Rate limit exceeded. Retry after " + retryAfterSeconds + " seconds.");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
