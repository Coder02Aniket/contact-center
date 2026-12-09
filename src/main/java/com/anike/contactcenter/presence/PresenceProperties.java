package com.anike.contactcenter.presence;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sessionTtl how long a Redis session set survives without being refreshed. It is
 *                   a crash backstop only: STOMP heartbeats close dead connections and
 *                   the disconnect event is what normally marks an agent offline
 */
@ConfigurationProperties(prefix = "app.presence")
public record PresenceProperties(Duration sessionTtl) {
}
