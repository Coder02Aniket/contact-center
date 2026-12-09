package com.anike.contactcenter.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.refresh-cookie")
public record RefreshCookieProperties(String name, boolean secure, String sameSite, String path) {
}
