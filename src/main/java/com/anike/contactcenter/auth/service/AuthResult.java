package com.anike.contactcenter.auth.service;

public record AuthResult(String accessToken, long expiresInSeconds, String refreshToken) {
}
