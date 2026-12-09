package com.anike.contactcenter.auth.web;

import com.anike.contactcenter.auth.config.JwtProperties;
import com.anike.contactcenter.auth.config.RefreshCookieProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Arrays;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Owns every detail of the refresh cookie in one place: name, flags, lifetime and
 * the lookup that reads it back. httpOnly means scripts cannot exfiltrate it, and
 * SameSite=Strict is the CSRF defence for the one cookie-authenticated route.
 */
@Component
public class RefreshCookieFactory {

    private final RefreshCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public RefreshCookieFactory(RefreshCookieProperties cookieProperties, JwtProperties jwtProperties) {
        this.cookieProperties = cookieProperties;
        this.jwtProperties = jwtProperties;
    }

    public ResponseCookie create(String value) {
        return build(value, jwtProperties.refreshTokenTtl());
    }

    public ResponseCookie clear() {
        return build("", Duration.ZERO);
    }

    public String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies)
                .filter(cookie -> cookieProperties.name().equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(cookieProperties.name(), value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path())
                .maxAge(maxAge)
                .build();
    }
}
