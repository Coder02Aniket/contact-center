package com.anike.contactcenter.auth.security;

import com.anike.contactcenter.auth.config.JwtProperties;
import com.anike.contactcenter.auth.domain.RefreshToken;
import com.anike.contactcenter.auth.repository.RefreshTokenRepository;
import com.anike.contactcenter.common.error.InvalidRefreshTokenException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues, rotates and revokes opaque refresh tokens. Only the SHA-256 hash is
 * persisted; the raw value exists in memory and in the client's cookie.
 */
@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public String issue(UUID userId) {
        Instant now = clock.instant();
        String rawToken = generateRawToken();
        repository.save(RefreshToken.issue(
                userId,
                UUID.randomUUID(),
                RefreshTokenHasher.sha256Hex(rawToken),
                now,
                now.plus(properties.refreshTokenTtl())));
        return rawToken;
    }

    /**
     * Rotation is the only way to extend a session. A token that was already rotated
     * is treated as stolen: the whole family is revoked and the caller gets a 401.
     *
     * noRollbackFor is required: the reuse and expiry branches revoke the family and
     * then throw, and that revocation has to be committed instead of rolled back
     * along with the exception.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public RotatedRefreshToken rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }
        Instant now = clock.instant();
        RefreshToken current = repository.findByTokenHash(RefreshTokenHasher.sha256Hex(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        if (current.isRevoked()) {
            repository.revokeFamily(current.getFamilyId(), now);
            throw new InvalidRefreshTokenException("This refresh token was already used; the session has been signed out");
        }
        if (current.isExpired(now)) {
            repository.revokeFamily(current.getFamilyId(), now);
            throw new InvalidRefreshTokenException("The refresh token has expired");
        }

        current.revoke(now);
        String nextRawToken = generateRawToken();
        repository.save(RefreshToken.issue(
                current.getUserId(),
                current.getFamilyId(),
                RefreshTokenHasher.sha256Hex(nextRawToken),
                now,
                now.plus(properties.refreshTokenTtl())));
        return new RotatedRefreshToken(current.getUserId(), nextRawToken);
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        repository.findByTokenHash(RefreshTokenHasher.sha256Hex(rawToken))
                .ifPresent(token -> repository.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record RotatedRefreshToken(UUID userId, String value) {
    }
}
