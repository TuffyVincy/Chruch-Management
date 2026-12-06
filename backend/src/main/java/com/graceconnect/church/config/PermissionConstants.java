package com.graceconnect.church.config;

import java.util.*;

public final class PermissionConstants {

    public static final String DASHBOARD_VIEW = "DASHBOARD_VIEW";
    public static final String FAMILIES_VIEW = "FAMILIES_VIEW";
    public static final String FAMILIES_MANAGE = "FAMILIES_MANAGE";
    public static final String EVENTS_VIEW = "EVENTS_VIEW";
    public static final String EVENTS_MANAGE = "EVENTS_MANAGE";
    public static final String ACCOUNTS_VIEW = "ACCOUNTS_VIEW";
    public static final String ACCOUNTS_MANAGE = "ACCOUNTS_MANAGE";
    public static final String EMAIL_SEND = "EMAIL_SEND";
    public static final String SETTINGS_MANAGE = "SETTINGS_MANAGE";
    public static final String RECORDS_DELETE = "RECORDS_DELETE";

    public static final List<String> ALL_PERMISSIONS = List.of(
            DASHBOARD_VIEW,
            FAMILIES_VIEW,
            FAMILIES_MANAGE,
            EVENTS_VIEW,
            EVENTS_MANAGE,
            ACCOUNTS_VIEW,
            ACCOUNTS_MANAGE,
            EMAIL_SEND,
            SETTINGS_MANAGE,
            RECORDS_DELETE
    );

    public static final Set<String> ALLOWED_ROLES = Collections.unmodifiableSet(
            new LinkedHashSet<>(List.of("ADMIN", "PASTOR", "TREASURER", "STAFF", "VIEWER"))
    );

    public static final Map<String, List<String>> ROLE_PRESETS;

    static {
        Map<String, List<String>> presets = new LinkedHashMap<>();
        presets.put("ADMIN", ALL_PERMISSIONS);
        presets.put("PASTOR", List.of(
                DASHBOARD_VIEW,
                FAMILIES_VIEW,
                FAMILIES_MANAGE,
                EVENTS_VIEW,
                EVENTS_MANAGE,
                ACCOUNTS_VIEW,
                EMAIL_SEND,
                SETTINGS_MANAGE
        ));
        presets.put("TREASURER", List.of(
                DASHBOARD_VIEW,
                ACCOUNTS_VIEW,
                ACCOUNTS_MANAGE
        ));
        presets.put("STAFF", List.of(
                DASHBOARD_VIEW,
                FAMILIES_VIEW,
                FAMILIES_MANAGE,
                EVENTS_VIEW,
                EVENTS_MANAGE,
                EMAIL_SEND
        ));
        presets.put("VIEWER", List.of(
                DASHBOARD_VIEW,
                FAMILIES_VIEW,
                EVENTS_VIEW,
                ACCOUNTS_VIEW
        ));
        ROLE_PRESETS = Collections.unmodifiableMap(presets);
    }

    private PermissionConstants() {
    }

    public static String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Role is required.");
        }
        String normalized = role.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid role '" + role + "'. Allowed roles: " + String.join(", ", ALLOWED_ROLES));
        }
        return normalized;
    }

    public static List<String> getDefaultPermissionsForRole(String role) {
        String normalized = normalizeRole(role);
        if ("ADMIN".equals(normalized)) {
            return ALL_PERMISSIONS;
        }
        return ROLE_PRESETS.getOrDefault(normalized, List.of());
    }

    public static List<String> resolveEffectivePermissions(String role, String rawPermissions) {
        String normalized = normalizeRole(role);
        if ("ADMIN".equals(normalized)) {
            return ALL_PERMISSIONS;
        }
        if (rawPermissions == null) {
            return getDefaultPermissionsForRole(normalized);
        }
        if (rawPermissions.isBlank()) {
            return List.of();
        }
        Set<String> requested = new HashSet<>();
        for (String token : rawPermissions.split(",")) {
            if (token != null && !token.isBlank()) {
                requested.add(token.trim().toUpperCase(Locale.ROOT));
            }
        }
        return ALL_PERMISSIONS.stream()
                .filter(requested::contains)
                .toList();
    }

    public static String serializePermissions(String role, Collection<String> permissions) {
        String normalized = normalizeRole(role);
        if ("ADMIN".equals(normalized)) {
            return String.join(",", ALL_PERMISSIONS);
        }
        if (permissions == null || permissions.isEmpty()) {
            return "";
        }
        Set<String> requested = new HashSet<>();
        for (String token : permissions) {
            if (token != null && !token.isBlank()) {
                requested.add(token.trim().toUpperCase(Locale.ROOT));
            }
        }
        List<String> canonical = ALL_PERMISSIONS.stream()
                .filter(requested::contains)
                .toList();
        return canonical.isEmpty() ? "" : String.join(",", canonical);
    }
}
