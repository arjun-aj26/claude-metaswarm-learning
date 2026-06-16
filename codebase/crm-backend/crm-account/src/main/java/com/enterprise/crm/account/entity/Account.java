package com.enterprise.crm.account.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "accounts")
@Getter
@Setter
@NoArgsConstructor
public class Account extends BaseAuditEntity {

    @Column(name = "account_number", nullable = false, updatable = false, length = 20)
    private String accountNumber;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "account_type", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private AccountType accountType = AccountType.PROSPECT;

    @Column(name = "industry_id")
    private Short industryId;

    @Column(length = 500)
    private String website;

    @Column(length = 30)
    private String phone;

    @Column(name = "employee_count")
    private Integer employeeCount;

    @Column(name = "annual_revenue", precision = 18, scale = 2)
    private BigDecimal annualRevenue;

    @Column(name = "currency_code", length = 3)
    private String currencyCode = "USD";

    @Column(name = "country_iso2", length = 2)
    private String countryIso2;

    @Column(name = "billing_street")
    private String billingStreet;

    @Column(name = "billing_city", length = 100)
    private String billingCity;

    @Column(name = "billing_state", length = 100)
    private String billingState;

    @Column(name = "billing_postal_code", length = 20)
    private String billingPostalCode;

    @Column(name = "billing_country", length = 2)
    private String billingCountry;

    @Column(name = "shipping_street")
    private String shippingStreet;

    @Column(name = "shipping_city", length = 100)
    private String shippingCity;

    @Column(name = "shipping_state", length = 100)
    private String shippingState;

    @Column(name = "shipping_postal_code", length = 20)
    private String shippingPostalCode;

    @Column(name = "shipping_country", length = 2)
    private String shippingCountry;

    @Column(name = "parent_account_id")
    private UUID parentAccountId;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "team_id")
    private UUID teamId;

    @Column(name = "sla_tier", length = 20)
    private String slaTier = "STANDARD";

    @Column(name = "health_score")
    private Short healthScore;

    @Type(ListArrayType.class)
    @Column(name = "tags", columnDefinition = "text[]")
    private List<String> tags = new ArrayList<>();

    @Type(JsonBinaryType.class)
    @Column(name = "custom_fields", columnDefinition = "jsonb")
    private Map<String, Object> customFields = new HashMap<>();

    @Column(columnDefinition = "text")
    private String description;

    public enum AccountType {
        PROSPECT, CUSTOMER, PARTNER, VENDOR, COMPETITOR, OTHER
    }
}
