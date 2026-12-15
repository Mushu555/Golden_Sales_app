package com.goldensales.auth.user;

import java.util.Set;

/** Roles allowed by the chk_users_role constraint. */
public final class Role {

    public static final String USER = "USER";
    public static final String ADMIN = "ADMIN";

    private static final Set<String> ALL = Set.of(USER, ADMIN);

    private Role() {
    }

    public static String require(String role) {
        if (role == null || !ALL.contains(role)) {
            throw new IllegalArgumentException("Role must be USER or ADMIN");
        }
        return role;
    }

    public static boolean isValid(String role) {
        return role != null && ALL.contains(role);
    }
}
