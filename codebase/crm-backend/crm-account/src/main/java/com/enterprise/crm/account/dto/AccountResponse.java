package com.enterprise.crm.account.dto;

import com.enterprise.crm.account.entity.Account.AccountType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class AccountResponse {
    private UUID id;
    private String accountNumber;
    private String name;
    private AccountType accountType;
    private Short industryId;
    private String website;
    private String phone;
    private Integer employeeCount;
    private BigDecimal annualRevenue;
    private String currencyCode;
    private String countryIso2;
    private String billingStreet;
    private String billingCity;
    private String billingState;
    private String billingPostalCode;
    private String billingCountry;
    private String shippingStreet;
    private String shippingCity;
    private String shippingState;
    private String shippingPostalCode;
    private String shippingCountry;
    private UUID parentAccountId;
    private UUID ownerUserId;
    private UUID teamId;
    private String slaTier;
    private Short healthScore;
    private String description;
    private List<String> tags;
    private Map<String, Object> customFields;
    private Instant createdAt;
    private Instant updatedAt;
    private UUID createdBy;
    private UUID updatedBy;
    private Long version;
}
