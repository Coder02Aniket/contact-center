package com.anike.contactcenter.presence;

import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.service.AgentDirectory;
import com.anike.contactcenter.routing.service.AgentLifecycle;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Presence for agents, backed by two pieces of state with different jobs:
 *
 * <ul>
 *   <li>{@code agents.status} in PostgreSQL is what routing reads when it picks a chat.
 *       It stays the single source of truth for eligibility.</li>
 *   <li>A Redis set per account ({@code presence:user:{id}}) records the live STOMP
 *       sessions. This answers the one question Postgres cannot: whether the last tab
 *       closed or another one is still open. The key carries a TTL refreshed by a
 *       scheduled task, so a crashed process cannot leave an agent pinned online
 *       forever.</li>
 * </ul>
 *
 * <p>Customers and supervisors have no presence side effects: only an account with an
 * agent profile is tracked.
 */
@Service
public class RedisPresenceService implements PresenceService {

    private static final Logger log = LoggerFactory.getLogger(RedisPresenceService.class);
    private static final String KEY_PREFIX = "presence:user:";

    private final StringRedisTemplate redis;
    private final AgentDirectory agentDirectory;
    private final AgentLifecycle agentLifecycle;
    private final Duration sessionTtl;
    private final Set<UUID> onlineUsers = ConcurrentHashMap.newKeySet();

    public RedisPresenceService(
            StringRedisTemplate redis,
            AgentDirectory agentDirectory,
            AgentLifecycle agentLifecycle,
            PresenceProperties properties) {
        if (properties.sessionTtl() == null || properties.sessionTtl().isZero() || properties.sessionTtl().isNegative()) {
            throw new IllegalArgumentException("app.presence.session-ttl must be positive");
        }
        this.redis = redis;
        this.agentDirectory = agentDirectory;
        this.agentLifecycle = agentLifecycle;
        this.sessionTtl = properties.sessionTtl();
    }

    @Override
    public void connected(UUID userId, String sessionId) {
        Optional<UUID> agentId = agentDirectory.agentIdForUser(userId);
        if (agentId.isEmpty()) {
            return;
        }
        String key = key(userId);
        redis.opsForSet().add(key, sessionId);
        redis.expire(key, sessionTtl);
        onlineUsers.add(userId);
        agentLifecycle.markAvailable(agentId.get());
    }

    @Override
    public void disconnected(UUID userId, String sessionId) {
        Optional<UUID> agentId = agentDirectory.agentIdForUser(userId);
        if (agentId.isEmpty()) {
            return;
        }
        String key = key(userId);
        redis.opsForSet().remove(key, sessionId);
        Long remaining = redis.opsForSet().size(key);
        if (remaining == null || remaining == 0) {
            redis.delete(key);
            onlineUsers.remove(userId);
            agentLifecycle.markOffline(agentId.get());
            log.info("Agent {} went offline: no STOMP sessions left", agentId.get());
        }
    }

    @Override
    public void changeStatus(UUID userId, AgentStatus status) {
        UUID agentId = agentDirectory.agentIdForUser(userId)
                .orElseThrow(() -> new AccessDeniedException("No agent profile is linked to this account"));
        agentLifecycle.setStatus(agentId, status);
    }

    /**
     * Heartbeats keep the socket alive; this keeps the Redis backstop alive alongside it.
     * `expire` on a missing key is a no-op, so a key that already expired is not revived.
     */
    @Scheduled(fixedDelayString = "${app.presence.refresh-interval-ms:30000}")
    public void refreshSessionTtls() {
        for (UUID userId : onlineUsers) {
            try {
                redis.expire(key(userId), sessionTtl);
            } catch (RuntimeException exception) {
                log.warn("Could not refresh the presence TTL for user {}", userId, exception);
            }
        }
    }

    @Override
    public void reconcileAfterRestart() {
        clearSessionKeys();
        int requeued = agentLifecycle.resetPresence();
        if (requeued > 0) {
            log.warn("Startup reconciliation returned {} in-progress chat(s) to the queue", requeued);
        }
    }

    /**
     * Stale sets are what make a restart briefly wrong: a key that has not reached its TTL
     * yet would make the first real disconnect look like "another tab is still open", and
     * the agent would stay AVAILABLE with nobody connected. No session can predate this
     * process, so every key is stale by definition. SCAN keeps this from blocking Redis
     * the way KEYS would.
     */
    private void clearSessionKeys() {
        onlineUsers.clear();
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions()
                .match(KEY_PREFIX + "*")
                .count(256)
                .build())) {
            List<String> batch = new ArrayList<>();
            while (cursor.hasNext()) {
                batch.add(cursor.next());
                if (batch.size() == 256) {
                    redis.delete(batch);
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                redis.delete(batch);
            }
        }
    }

    private static String key(UUID userId) {
        return KEY_PREFIX + userId;
    }
}
