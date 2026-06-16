package com.enterprise.crm.account.entity;

import com.enterprise.crm.common.persistence.BaseAuditEntity;
import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "contacts")
@Getter
@Setter
@NoArgsConstructor
public class Contact extends BaseAuditEntity {

    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(columnDefinition = "text")
    private String email;                  // PII: stored encrypted by app layer

    @Column(name = "email_hash")
    private String emailHash;              // SHA-256 for dedup

    @Column(name = "phone_mobile", columnDefinition = "text")
    private String phoneMobile;            // PII: encrypted at app layer

    @Column(name = "phone_work", length = 30)
    private String phoneWork;

    @Column(length = 100)
    private String title;

    @Column(length = 100)
    private String department;

    @Column(name = "linkedin_url", length = 500)
    private String linkedinUrl;

    @Column(name = "twitter_handle", length = 100)
    private String twitterHandle;

    @Column(name = "mailing_street", columnDefinition = "text")
    private String mailingStreet;

    @Column(name = "mailing_city", length = 100)
    private String mailingCity;

    @Column(name = "mailing_state", length = 100)
    private String mailingState;

    @Column(name = "mailing_postal_code", length = 20)
    private String mailingPostalCode;

    @Column(name = "mailing_country", length = 2)
    private String mailingCountry;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "lead_source", length = 50)
    private String leadSource;

    @Column(name = "do_not_contact", nullable = false)
    private boolean doNotContact = false;

    @Column(name = "preferred_channel", length = 20)
    private String preferredChannel = "EMAIL";

    @Column(name = "timezone_id")
    private Short timezoneId;

    @Type(ListArrayType.class)
    @Column(name = "tags", columnDefinition = "text[]")
    private List<String> tags = new ArrayList<>();

    @Type(JsonBinaryType.class)
    @Column(name = "custom_fields", columnDefinition = "jsonb")
    private Map<String, Object> customFields = new HashMap<>();

    @Column(columnDefinition = "text")
    private String description;

    @Transient
    public String getFullName() {
        return firstName + " " + lastName;
    }
}
