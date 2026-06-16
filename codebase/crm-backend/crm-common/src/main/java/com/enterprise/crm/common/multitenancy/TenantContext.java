package com.enterprise.crm.common.multitenancy;

import java.util.UUID;

public final class TenantContext {

    private static final InheritableThreadLocal<String> tenantSlug = new InheritableThreadLocal<>();
    private static final InheritableThreadLocal<UUID>   tenantId   = new InheritableThreadLocal<>();

    private TenantContext() {}

    public static void setTenantSlug(String slug) {
        tenantSlug.set(slug);
    }

    public static String getTenantSlug() {
        return tenantSlug.get();
    }

    public static void setTenantId(UUID id) {
        tenantId.set(id);
    }

    public static UUID getTenantId() {
        return tenantId.get();
    }

    public static void set(UUID id, String slug) {
        tenantId.set(id);
        tenantSlug.set(slug);
    }

    public static void clear() {
        tenantId.remove();
        tenantSlug.remove();
    }

    public static boolean isSet() {
        return tenantSlug.get() != null;
    }
}
