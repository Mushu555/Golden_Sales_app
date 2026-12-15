package com.goldensales.auth;

import com.goldensales.auth.security.JwtService;
import com.goldensales.auth.user.Role;
import com.goldensales.auth.user.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTests {

    // 64-byte key: jjwt would pick HS512 for this unless HS256 is forced.
    private static final String SECRET = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                    .getBytes(StandardCharsets.UTF_8));

    @Test
    void tokenCarriesUserIdAndRoleAndIsAlwaysHs256() {
        JwtService service = new JwtService(SECRET, 60_000);
        User user = new User("Asha", "asha@example.com", "hash", Role.ADMIN);
        ReflectionTestUtils.setField(user, "id", 42L);

        String token = service.generateToken(user);

        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]),
                StandardCharsets.UTF_8);
        assertTrue(header.contains("\"HS256\""), header);

        Claims claims = service.parseToken(token);
        assertEquals("asha@example.com", claims.getSubject());
        assertEquals(42L, claims.get("userId", Long.class));
        assertEquals("ADMIN", claims.get("role", String.class));
    }

    @Test
    void rejectsShortSecrets() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalStateException.class, () -> new JwtService(shortSecret, 60_000));
    }
}
