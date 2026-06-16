package com.enterprise.crm.common.security;

import org.springframework.security.core.Authentication;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;

public record UserContext(
        UUID   userId,
        UUID   tenantId,
        String tenantSlug,
        String email,
        Set<String> roles,
        Set<String> permissions
) {

    public static UserContext fromAuthentication(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof CrmPrincipal principal)) {
            throw new IllegalStateException("No authenticated CRM principal in SecurityContext");
        }
        return new UserContext(
                principal.userId(),
                principal.tenantId(),
                principal.tenantSlug(),
                principal.email(),
                principal.roles(),
                principal.permissions()
        );
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public static UserContext anonymous() {
        return new UserContext(null, null, null, "anonymous",
                Collections.emptySet(), Collections.emptySet());
    }
}
