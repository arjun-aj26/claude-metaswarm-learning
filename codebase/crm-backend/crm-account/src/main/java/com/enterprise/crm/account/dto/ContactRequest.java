package com.enterprise.crm.account.dto;

import com.enterprise.crm.common.validation.E164Phone;
import com.enterprise.crm.common.validation.IsoCountryCode;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class ContactRequest {

    private UUID accountId;

    @NotBlank(message = "First name is required")
    @Size(max = 100)
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Size(max = 100)
    private String lastName;

    @Email(message = "Must be a valid email address")
    private String email;

    @E164Phone
    private String phoneMobile;

    @Size(max = 30)
    private String phoneWork;

    @Size(max = 100)
    private String title;

    @Size(max = 100)
    private String department;

    @Size(max = 500)
    private String linkedinUrl;

    @Size(max = 100)
    private String twitterHandle;

    private String mailingStreet;
    private String mailingCity;
    private String mailingState;
    private String mailingPostalCode;

    @IsoCountryCode
    private String mailingCountry;

    private UUID ownerUserId;
    private String leadSource;
    private boolean doNotContact;
    private String preferredChannel;
    private Short timezoneId;
    private String description;
    private List<String> tags;
    private Map<String, Object> customFields;
}
