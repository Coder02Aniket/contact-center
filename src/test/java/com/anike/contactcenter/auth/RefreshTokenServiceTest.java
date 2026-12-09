package com.anike.contactcenter.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anike.contactcenter.auth.config.JwtProperties;
import com.anike.contactcenter.auth.domain.RefreshToken;
import com.anike.contactcenter.auth.repository.RefreshTokenRepository;
import com.anike.contactcenter.auth.security.RefreshTokenService;
import com.anike.contactcenter.auth.security.RefreshTokenService.RotatedRefreshToken;
import com.anike.contactcenter.common.error.InvalidRefreshTokenException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID FAMILY_ID = UUID.randomUUID();

    @Mock
    private RefreshTokenRepository repository;

    private final JwtProperties properties =
            new JwtProperties("unit-test-secret-value-at-least-32-bytes", "contact-center-test",
                    Duration.ofMinutes(15), Duration.ofDays(7));

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repository, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void issuedTokenIsStoredAsAHashNeverInPlainText() {
        String rawToken = service.issue(USER_ID);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertThat(rawToken).isNotBlank();
        assertThat(saved.getTokenHash())
                .hasSize(64)
                .matches("[0-9a-f]{64}")
                .isNotEqualTo(rawToken);
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(saved.isRevoked()).isFalse();
    }

    @Test
    void rotationRevokesTheCurrentTokenAndIssuesANewOneInTheSameFamily() {
        RefreshToken stored = activeToken();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));

        RotatedRefreshToken rotated = service.rotate("current-raw-token");

        assertThat(rotated.userId()).isEqualTo(USER_ID);
        assertThat(stored.isRevoked()).isTrue();

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken replacement = captor.getValue();
        assertThat(replacement.getFamilyId()).isEqualTo(FAMILY_ID);
        assertThat(replacement.getTokenHash()).isNotEqualTo(stored.getTokenHash());
        assertThat(replacement.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
    }

    @Test
    void reusedTokenRevokesTheWholeFamily() {
        RefreshToken stored = activeToken();
        stored.revoke(NOW.minus(Duration.ofMinutes(10)));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.rotate("stolen-raw-token"))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessageContaining("already used");

        verify(repository).revokeFamily(FAMILY_ID, NOW);
        verify(repository, never()).save(any());
    }

    @Test
    void expiredTokenRevokesTheFamilyAndIsRejected() {
        RefreshToken expired = RefreshToken.issue(
                USER_ID, FAMILY_ID, "hash", NOW.minus(Duration.ofDays(8)), NOW.minus(Duration.ofSeconds(1)));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.rotate("expired-raw-token"))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessageContaining("expired");

        verify(repository).revokeFamily(FAMILY_ID, NOW);
        verify(repository, never()).save(any());
    }

    @Test
    void unknownTokenIsRejectedWithoutSideEffects() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotate("never-issued"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository, never()).revokeFamily(any(), any());
        verify(repository, never()).save(any());
    }

    @Test
    void revokingAnUnknownTokenIsSilentlyIgnored() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        service.revoke("never-issued");

        verify(repository, never()).revokeFamily(any(), any());
    }

    @Test
    void revokingAKnownTokenRevokesItsFamily() {
        RefreshToken stored = activeToken();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));

        service.revoke("current-raw-token");

        verify(repository).revokeFamily(FAMILY_ID, NOW);
    }

    private RefreshToken activeToken() {
        return RefreshToken.issue(USER_ID, FAMILY_ID, "previous-hash", NOW.minus(Duration.ofMinutes(5)),
                NOW.plus(Duration.ofDays(6)));
    }
}
