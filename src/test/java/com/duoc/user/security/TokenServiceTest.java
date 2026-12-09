package com.duoc.user.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import com.duoc.user.model.Role;

@DisplayName("TokenService")
class TokenServiceTest {

    private static final String SECRET = "test-secret-with-at-least-32-bytes!!";
    private static final String ISSUER = "musicstore-user";

    private JwtConfig config;
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        config = new JwtConfig(SECRET, ISSUER);
        tokenService = new TokenService(config.jwtEncoder(), ISSUER, 60);
    }

    @Test
    @DisplayName("Should issue a token that carries the username and the role")
    void shouldIssueTokenWithUsernameAndRole() {
        String token = tokenService.issue("admin", Role.ADMIN).getTokenValue();

        Jwt decoded = config.jwtDecoder().decode(token);
        List<String> authorities = config.jwtAuthenticationConverter().convert(decoded).getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertEquals("admin", decoded.getSubject());
        assertTrue(authorities.contains("ROLE_ADMIN"));
        assertFalse(authorities.contains("ROLE_USER"));
    }

    @Test
    @DisplayName("Should issue a token that expires after the configured minutes")
    void shouldIssueTokenWithConfiguredExpiration() {
        Jwt token = tokenService.issue("user1", Role.USER);

        assertEquals(Duration.ofMinutes(60), Duration.between(token.getIssuedAt(), token.getExpiresAt()));
    }

    @Test
    @DisplayName("Should not accept a token from another issuer")
    void shouldNotAcceptTokenFromAnotherIssuer() {
        TokenService foreign = new TokenService(config.jwtEncoder(), "another-issuer", 60);
        String token = foreign.issue("user1", Role.USER).getTokenValue();

        assertThrows(JwtException.class, () -> config.jwtDecoder().decode(token));
    }

    @Test
    @DisplayName("Should not accept a token signed with another secret")
    void shouldNotAcceptTokenSignedWithAnotherSecret() {
        JwtConfig other = new JwtConfig("another-secret-with-at-least-32-bytes", ISSUER);
        String token = new TokenService(other.jwtEncoder(), ISSUER, 60).issue("user1", Role.USER).getTokenValue();

        assertThrows(JwtException.class, () -> config.jwtDecoder().decode(token));
    }

    @Test
    @DisplayName("Should not accept an expired token")
    void shouldNotAcceptExpiredToken() {
        Instant oneHourAgo = Instant.now().minus(Duration.ofHours(1));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject("user1")
                .issuedAt(oneHourAgo.minus(Duration.ofHours(1)))
                .expiresAt(oneHourAgo)
                .claim(JwtConfig.ROLES_CLAIM, List.of("USER"))
                .build();
        String token = config.jwtEncoder()
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        assertThrows(JwtException.class, () -> config.jwtDecoder().decode(token));
    }

    @Test
    @DisplayName("Should not start with a secret shorter than 32 bytes")
    void shouldNotStartWithShortSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtConfig("short", ISSUER));
    }
}
