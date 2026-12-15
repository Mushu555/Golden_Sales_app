package com.goldensales.auth.user;

import jakarta.validation.constraints.Pattern;

/** Both fields are optional; only the ones present are changed. */
public record UpdateUserRequest(
        @Pattern(regexp = "USER|ADMIN", message = "must be USER or ADMIN")
        String role,
        Boolean active
) {}
