package com.anike.contactcenter.auth;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anike.contactcenter.auth.config.JwtProperties;
import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.security.JwtTokenService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtTokenServiceTest {

    private static final String SECRET = "unit-test-secret-value-at-least-32-bytes";
    private static final String ISSUER = "https://contact-center.local";

    private final SecretKey key = new SecretKeySpec(SECRET.getBytes(UTF_8), "HmacSHA256");
    private final JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    private final JwtProperties properties = new JwtProperties(SECRET, ISSUER, Duration.ofMinutes(15), Duration.ofDays(7));
    private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private final JwtTokenService tokenService =
            new JwtTokenService(encoder, properties, Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void issuedTokenCarriesSubjectEmailRolesIssuerAndExpiry() {
        UUID userId = UUID.randomUUID();

        String token = tokenService.issue(userId, "agent@example.com", Role.AGENT).value();
        Jwt decoded = decoder().decode(token);

        assertThat(decoded.getSubject()).isEqualTo(userId.toString());
        assertThat(decoded.getClaimAsString("email")).isEqualTo("agent@example.com");
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("AGENT");
        assertThat(decoded.getIssuer().toString()).isEqualTo(ISSUER);
        assertThat(decoded.getIssuedAt()).isEqualTo(now);
        assertThat(decoded.getExpiresAt()).isEqualTo(now.plus(Duration.ofMinutes(15)));
    }

    @Test
    void tokenLifetimeIsReportedInSeconds() {
        long expiresIn = tokenService.issue(UUID.randomUUID(), "user@example.com", Role.CUSTOMER).expiresInSeconds();

        assertThat(expiresIn).isEqualTo(900);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = tokenService.issue(UUID.randomUUID(), "user@example.com", Role.CUSTOMER).value();
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThatThrownBy(() -> decoder().decode(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        SecretKey otherKey = new SecretKeySpec("another-secret-value-at-least-32-bytes".getBytes(UTF_8), "HmacSHA256");
        String foreignToken = new NimbusJwtEncoder(new ImmutableSecret<>(otherKey))
                .encode(org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                        org.springframework.security.oauth2.jwt.JwsHeader.with(MacAlgorithm.HS256).build(),
                        org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
                                .issuer(ISSUER)
                                .subject(UUID.randomUUID().toString())
                                .issuedAt(now)
                                .expiresAt(now.plusSeconds(600))
                                .build()))
                .getTokenValue();

        assertThatThrownBy(() -> decoder().decode(foreignToken)).isInstanceOf(JwtException.class);
    }

    private JwtDecoder decoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }
}
