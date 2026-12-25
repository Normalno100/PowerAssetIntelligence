package com.powerassetintelligence.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-with-at-least-32-characters-for-hmac";

    private final JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000);

    @Test
    void generatedTokenHasSubjectUserRoleAndValidSignature() {
        String token = provider.generateToken("admin");

        assertThat(provider.isTokenValid(token)).isTrue();
        assertThat(provider.getUsernameFromToken(token)).isEqualTo("admin");
        assertThat(provider.getRolesFromToken(token)).containsExactly("USER");
    }

    @Test
    void expiredTokenIsInvalid() {
        JwtTokenProvider shortLived = new JwtTokenProvider(SECRET, -1_000);
        String token = shortLived.generateToken("admin");

        assertThat(shortLived.isTokenValid(token)).isFalse();
    }

    @Test
    void tamperedTokenIsInvalid() {
        String token = provider.generateToken("admin");
        String[] parts = token.split("\\.");
        String tamperedPayload = (parts[1].charAt(0) == 'e' ? "f" : "e") + parts[1].substring(1);
        String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

        assertThat(provider.isTokenValid(tampered)).isFalse();
        assertThat(provider.isTokenValid("not-a-jwt")).isFalse();
        assertThat(provider.isTokenValid("")).isFalse();
    }

    @Test
    void readsCollectionRolesFromClaim() {
        String token = signedToken("alice", Map.of("roles", List.of("ADMIN", "AUDITOR")));

        assertThat(provider.getRolesFromToken(token)).containsExactly("ADMIN", "AUDITOR");
    }

    @Test
    void keepsRolePrefixAsIs() {
        String token = signedToken("alice", Map.of("roles", List.of("ROLE_ADMIN")));

        assertThat(provider.getRolesFromToken(token)).containsExactly("ROLE_ADMIN");
    }

    @Test
    void returnsEmptyRolesWhenClaimIsMissingOrBlank() {
        String missingRoles = signedToken("alice", Map.of("other", "value"));
        String blankRole = signedToken("alice", Map.of("roles", " "));

        assertThat(provider.getRolesFromToken(missingRoles)).isEmpty();
        assertThat(provider.getRolesFromToken(blankRole)).isEmpty();
    }

    @Test
    void failsFastWhenSecretIsBlankOrTooShort() {
        assertThatThrownBy(() -> new JwtTokenProvider(null, 60_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("security.jwt.secret must be configured");
        assertThatThrownBy(() -> new JwtTokenProvider("   ", 60_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("security.jwt.secret must be configured");
        assertThatThrownBy(() -> new JwtTokenProvider("too-short", 60_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    private String signedToken(String subject, Map<String, Object> claims) {
        Date now = new Date();
        return Jwts.builder()
                .subject(subject)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 60_000))
                .claims(claims)
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
