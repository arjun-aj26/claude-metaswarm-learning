package com.enterprise.crm.common.exception;

public final class ErrorCodes {

    private ErrorCodes() {}

    // Common
    public static final String COMMON_NOT_FOUND            = "CRM-COMMON-001";
    public static final String COMMON_VALIDATION_FAILED    = "CRM-COMMON-002";
    public static final String COMMON_UNAUTHORIZED         = "CRM-COMMON-003";
    public static final String COMMON_ACCESS_DENIED        = "CRM-COMMON-004";
    public static final String COMMON_CONFLICT             = "CRM-COMMON-005";
    public static final String COMMON_DUPLICATE            = "CRM-COMMON-006";
    public static final String COMMON_OPTIMISTIC_LOCK      = "CRM-COMMON-007";
    public static final String COMMON_BUSINESS_RULE        = "CRM-COMMON-008";
    public static final String COMMON_RATE_LIMIT_EXCEEDED  = "CRM-COMMON-009";
    public static final String COMMON_INTERNAL_ERROR       = "CRM-COMMON-500";
    public static final String COMMON_BAD_REQUEST          = "CRM-COMMON-010";
    public static final String COMMON_SERVICE_UNAVAILABLE  = "CRM-COMMON-503";

    // Account
    public static final String ACCT_NOT_FOUND              = "CRM-ACCT-001";
    public static final String ACCT_DUPLICATE_NAME         = "CRM-ACCT-002";
    public static final String ACCT_INVALID_PARENT         = "CRM-ACCT-003";
    public static final String ACCT_CIRCULAR_HIERARCHY     = "CRM-ACCT-004";
    public static final String ACCT_TEAM_NOT_FOUND         = "CRM-ACCT-005";
    public static final String ACCT_MERGE_FAILED           = "CRM-ACCT-006";

    // Contact
    public static final String CONT_NOT_FOUND              = "CRM-CONT-001";
    public static final String CONT_DUPLICATE_EMAIL        = "CRM-CONT-002";
    public static final String CONT_DO_NOT_CONTACT         = "CRM-CONT-003";
    public static final String CONT_CONSENT_REQUIRED       = "CRM-CONT-004";
    public static final String CONT_INVALID_RELATIONSHIP   = "CRM-CONT-005";

    // Lead
    public static final String LEAD_NOT_FOUND              = "CRM-LEAD-001";
    public static final String LEAD_ALREADY_CONVERTED      = "CRM-LEAD-002";
    public static final String LEAD_INVALID_STATUS_TRANSITION = "CRM-LEAD-003";
    public static final String LEAD_SCORING_MODEL_NOT_FOUND = "CRM-LEAD-004";
    public static final String LEAD_DUPLICATE_EMAIL        = "CRM-LEAD-005";
    public static final String LEAD_ASSIGNMENT_FAILED      = "CRM-LEAD-006";

    // Opportunity
    public static final String OPP_NOT_FOUND               = "CRM-OPP-001";
    public static final String OPP_PIPELINE_NOT_FOUND      = "CRM-OPP-002";
    public static final String OPP_STAGE_NOT_FOUND         = "CRM-OPP-003";
    public static final String OPP_INVALID_STAGE_TRANSITION = "CRM-OPP-004";
    public static final String OPP_ALREADY_CLOSED          = "CRM-OPP-005";
    public static final String OPP_CLOSE_DATE_PAST         = "CRM-OPP-006";
    public static final String OPP_NEGATIVE_AMOUNT         = "CRM-OPP-007";

    // Activity
    public static final String ACT_NOT_FOUND               = "CRM-ACT-001";
    public static final String ACT_INVALID_TYPE            = "CRM-ACT-002";
    public static final String ACT_ALREADY_COMPLETED       = "CRM-ACT-003";
    public static final String ACT_ATTACHMENT_NOT_FOUND    = "CRM-ACT-004";
    public static final String ACT_ATTACHMENT_TOO_LARGE    = "CRM-ACT-005";
    public static final String ACT_ATTACHMENT_TYPE_NOT_ALLOWED = "CRM-ACT-006";

    // Task
    public static final String TASK_NOT_FOUND              = "CRM-TASK-001";
    public static final String TASK_ALREADY_COMPLETED      = "CRM-TASK-002";
    public static final String TASK_INVALID_DUE_DATE       = "CRM-TASK-003";
    public static final String TASK_CIRCULAR_PARENT        = "CRM-TASK-004";
}
