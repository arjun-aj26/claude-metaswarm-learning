package com.enterprise.crm.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service("securityService")
public class SecurityService {

    public boolean hasLeadAccess(Authentication auth, UUID leadId) {
        return isSameTenant(auth) && (isAdmin(auth) || isOwnerOrHasPermission(auth, "LEAD_READ"));
    }

    public boolean hasAccountAccess(Authentication auth, UUID accountId) {
        return isSameTenant(auth) && (isAdmin(auth) || isOwnerOrHasPermission(auth, "ACCOUNT_READ"));
    }

    public boolean hasOpportunityAccess(Authentication auth, UUID opportunityId) {
        return isSameTenant(auth) && (isAdmin(auth) || isOwnerOrHasPermission(auth, "OPPORTUNITY_READ"));
    }

    public boolean hasContactAccess(Authentication auth, UUID contactId) {
        return isSameTenant(auth) && (isAdmin(auth) || isOwnerOrHasPermission(auth, "CONTACT_READ"));
    }

    public boolean hasActivityAccess(Authentication auth, UUID activityId) {
        return isSameTenant(auth) && (isAdmin(auth) || isOwnerOrHasPermission(auth, "ACTIVITY_READ"));
    }

    public boolean canWriteLead(Authentication auth) {
        return isSameTenant(auth) && (isAdmin(auth) || hasPermission(auth, "LEAD_WRITE"));
    }

    public boolean canWriteAccount(Authentication auth) {
        return isSameTenant(auth) && (isAdmin(auth) || hasPermission(auth, "ACCOUNT_WRITE"));
    }

    public boolean isOwner(Authentication auth, UUID ownerId) {
        if (auth == null || !(auth.getPrincipal() instanceof CrmPrincipal principal)) return false;
        return principal.userId().equals(ownerId);
    }

    public boolean isSameTenant(Authentication auth) {
        return auth != null && auth.isAuthenticated()
                && auth.getPrincipal() instanceof CrmPrincipal;
    }

    private boolean isAdmin(Authentication auth) {
        if (!(auth.getPrincipal() instanceof CrmPrincipal principal)) return false;
        return principal.hasRole("ADMIN") || principal.hasRole("SUPER_ADMIN");
    }

    private boolean hasPermission(Authentication auth, String permission) {
        if (!(auth.getPrincipal() instanceof CrmPrincipal principal)) return false;
        return principal.hasPermission(permission);
    }

    private boolean isOwnerOrHasPermission(Authentication auth, String permission) {
        return hasPermission(auth, permission) || hasPermission(auth, permission.replace("_READ", "_WRITE"));
    }
}
