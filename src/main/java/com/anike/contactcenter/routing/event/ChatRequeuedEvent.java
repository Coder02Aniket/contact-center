package com.anike.contactcenter.routing.event;

import java.util.UUID;

/**
 * Published when a chat leaves an agent and rejoins the queue. The chat module turns it
 * into a STOMP state notification so the customer sees the wait instead of a silent
 * disconnect.
 */
public record ChatRequeuedEvent(UUID chatId, UUID customerId, UUID agentId, Reason reason) {

    public enum Reason {
        TIMEOUT,
        AGENT_OFFLINE,
        STARTUP_RECONCILE
    }
}
