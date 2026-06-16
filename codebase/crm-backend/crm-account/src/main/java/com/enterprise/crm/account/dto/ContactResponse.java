package com.enterprise.crm.account.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class ContactResponse {
    private UUID id;
    private UUID accountId;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private String phoneMobile;
    private String phoneWork;
    private String title;
    private String department;
    private String linkedinUrl;
    private String twitterHandle;
    private String mailingStreet;
    private String mailingCity;
    private String mailingState;
    private String mailingPostalCode;
    private String mailingCountry;
    private UUID ownerUserId;
    private String leadSource;
    private boolean doNotContact;
    private String preferredChannel;
    private Short timezoneId;
    private String description;
    private List<String> tags;
    private Map<String, Object> customFields;
    private Instant createdAt;
    private Instant updatedAt;
    private UUID createdBy;
    private Long version;
}
