package com.goldensales.sales.support;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

/** Reads the claims that the auth service puts in its tokens. */
public final class JwtClaims {

    private JwtClaims() {
    }

    public static Long userId(Jwt jwt) {
        Object claim = jwt.getClaim("userId");

        if (!(claim instanceof Number userId) || userId.longValue() <= 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "JWT does not contain a valid user ID");
        }
        return userId.longValue();
    }

    public static boolean isAdmin(Jwt jwt) {
        return "ADMIN".equals(jwt.getClaimAsString("role"));
    }

    public static void requireAdmin(Jwt jwt, String message) {
        if (!isAdmin(jwt)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }
}
