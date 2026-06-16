package com.enterprise.crm.common.observability;

import com.enterprise.crm.common.security.CrmPrincipal;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import static org.springframework.core.Ordered.HIGHEST_PRECEDENCE;

@Component
@Order(HIGHEST_PRECEDENCE + 5)
@RequiredArgsConstructor
public class MdcLoggingFilter extends OncePerRequestFilter {

    private final Tracer tracer;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        try {
            Span span = tracer.currentSpan();
            if (span != null) {
                MDC.put("traceId", span.context().traceId());
                MDC.put("spanId",  span.context().spanId());
            }

            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof CrmPrincipal principal) {
                MDC.put("tenantId", principal.tenantId().toString());
                MDC.put("userId",   principal.userId().toString());
            }

            String path = request.getRequestURI();
            String module = deriveModule(path);
            MDC.put("module", module);

            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("traceId");
            MDC.remove("spanId");
            MDC.remove("tenantId");
            MDC.remove("userId");
            MDC.remove("module");
        }
    }

    private String deriveModule(String path) {
        if (path.contains("/accounts") || path.contains("/contacts")) return "ACCOUNT";
        if (path.contains("/leads"))       return "LEAD";
        if (path.contains("/opportunities")) return "OPPORTUNITY";
        if (path.contains("/activities") || path.contains("/tasks")) return "ACTIVITY";
        if (path.contains("/auth"))        return "AUTH";
        return "SYSTEM";
    }
}
