package com.enterprise.crm.lead.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class LeadConvertRequest {

    @NotNull
    private ConvertAction action;

    private UUID existingAccountId;
    private String newAccountName;
    private boolean createContact = true;
    private UUID newOwnerUserId;

    public enum ConvertAction {
        CREATE_NEW_ACCOUNT,
        USE_EXISTING_ACCOUNT
    }
}
