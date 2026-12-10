package com.anike.contactcenter.routing.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Published after a chat has been assigned. Routing does not know that a WebSocket
 * exists; the chat module listens for this and pushes the assignment to the agent's
 * user queue. The event carries the account id, not the agent profile id, because that
 * is what a STOMP user destination is keyed by.
 *
 * <p>{@code acceptDeadline} travels with the event so the console can draw the countdown
 * without learning the server's timeout configuration.
 */
public record ChatAssignedEvent(
        UUID chatId,
        UUID agentId,
        UUID agentUserId,
        UUID customerId,
        Instant assignedAt,
        Instant acceptDeadline) {
}
