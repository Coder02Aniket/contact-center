package com.anike.contactcenter.presence;

import com.anike.contactcenter.routing.domain.AgentStatus;
import java.util.UUID;

/**
 * STOMP-facing presence. The transport calls these methods; routing owns the agent row,
 * so every state change is delegated to {@code AgentLifecycle} rather than written here.
 */
public interface PresenceService {

    void connected(UUID userId, String sessionId);

    void disconnected(UUID userId, String sessionId);

    void changeStatus(UUID userId, AgentStatus status);

    /**
     * Called once at startup: no session can exist before the server accepts connections.
     */
    void reconcileAfterRestart();
}
