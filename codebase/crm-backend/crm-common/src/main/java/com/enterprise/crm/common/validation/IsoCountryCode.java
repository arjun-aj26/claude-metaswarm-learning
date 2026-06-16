package com.enterprise.crm.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = IsoCountryCodeValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface IsoCountryCode {
    String message() default "Must be a valid ISO 3166-1 alpha-2 country code (e.g. US, GB, IN)";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
