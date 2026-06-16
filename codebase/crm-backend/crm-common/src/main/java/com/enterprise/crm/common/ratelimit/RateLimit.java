package com.enterprise.crm.common.ratelimit;

import java.lang.annotation.*;

@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {
    String endpointGroup() default "DEFAULT";
}
