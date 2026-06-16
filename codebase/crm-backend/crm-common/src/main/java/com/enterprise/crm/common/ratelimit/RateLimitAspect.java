package com.enterprise.crm.common.ratelimit;

import com.enterprise.crm.common.security.CrmPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitAspect {

    private final RateLimitService rateLimitService;

    @Around("@annotation(rateLimit) || @within(rateLimit)")
    public Object enforceRateLimit(ProceedingJoinPoint pjp, RateLimit rateLimit) throws Throwable {
        if (rateLimit == null) {
            MethodSignature sig = (MethodSignature) pjp.getSignature();
            rateLimit = sig.getMethod().getDeclaringClass().getAnnotation(RateLimit.class);
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CrmPrincipal principal) {
            rateLimitService.checkLimit(principal.tenantId(), principal.userId(),
                    rateLimit.endpointGroup());
        }

        return pjp.proceed();
    }
}
