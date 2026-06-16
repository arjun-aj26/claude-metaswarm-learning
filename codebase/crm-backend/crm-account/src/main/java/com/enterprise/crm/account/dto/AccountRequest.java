package com.enterprise.crm.account.dto;

import com.enterprise.crm.account.entity.Account.AccountType;
import com.enterprise.crm.common.validation.IsoCountryCode;
import com.enterprise.crm.common.validation.IsoCurrencyCode;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class AccountRequest {

    @NotBlank(message = "Account name is required")
    @Size(max = 255)
    private String name;

    private AccountType accountType;

    private Short industryId;

    @Size(max = 500)
    private String website;

    @Size(max = 30)
    private String phone;

    @Min(0)
    private Integer employeeCount;

    @DecimalMin("0.00")
    private BigDecimal annualRevenue;

    @IsoCurrencyCode
    @Size(max = 3)
    private String currencyCode;

    @IsoCountryCode
    private String countryIso2;

    private String billingStreet;
    private String billingCity;
    private String billingState;
    private String billingPostalCode;

    @IsoCountryCode
    private String billingCountry;

    private String shippingStreet;
    private String shippingCity;
    private String shippingState;
    private String shippingPostalCode;

    @IsoCountryCode
    private String shippingCountry;

    private UUID parentAccountId;
    private UUID ownerUserId;
    private UUID teamId;

    private String slaTier;
    private String description;
    private List<String> tags;
    private Map<String, Object> customFields;
}
