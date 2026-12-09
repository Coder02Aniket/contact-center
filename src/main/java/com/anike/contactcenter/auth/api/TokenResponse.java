package com.anike.contactcenter.auth.api;

import com.anike.contactcenter.auth.service.AuthResult;

/**
 * The refresh token is deliberately absent: it only travels as an httpOnly cookie,
 * so frontend JavaScript can never read it.
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse from(AuthResult result) {
        return new TokenResponse(result.accessToken(), "Bearer", result.expiresInSeconds());
    }
}
