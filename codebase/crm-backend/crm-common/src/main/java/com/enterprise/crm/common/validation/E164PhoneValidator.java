package com.enterprise.crm.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

public class E164PhoneValidator implements ConstraintValidator<E164Phone, String> {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{1,14}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) return true; // null/blank allowed — use @NotBlank separately
        return E164.matcher(value).matches();
    }
}
