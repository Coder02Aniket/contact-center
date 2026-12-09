package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.AgentStatus;
import java.util.UUID;

/**
 * The presence module drives agent availability through this interface. Routing keeps
 * ownership of the agent row and of the chats that must be released when an agent goes
 * away; presence only reports the fact.
 */
public interface AgentLifecycle {

    /**
     * Flips an OFFLINE agent to AVAILABLE. A connected agent who had explicitly chosen
     * BUSY keeps that choice when a second tab opens.
     */
    void markAvailable(UUID agentId);

    /**
     * Applies an explicit presence choice. OFFLINE has the same side effect as a
     * disconnect: in-progress chats return to the queue.
     */
    void setStatus(UUID agentId, AgentStatus status);

    /**
     * Marks the agent OFFLINE and returns every ASSIGNED or ACTIVE chat to the queue,
     * releasing one capacity slot per chat. Idempotent: a second call finds no chats.
     */
    void markOffline(UUID agentId);

    /**
     * Startup reconciliation. No client can be connected while the application is
     * booting, so every agent is OFFLINE and nothing may still be in progress. Without
     * this, a crash would leave agents looking available and chats stuck with them.
     *
     * @return number of chats returned to the queue
     */
    int resetPresence();
}
