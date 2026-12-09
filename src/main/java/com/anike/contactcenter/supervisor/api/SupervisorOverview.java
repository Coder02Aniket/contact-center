package com.anike.contactcenter.supervisor.api;

import java.time.Instant;
import java.util.List;

/**
 * A complete picture of the floor at one instant. It is both the REST payload and the
 * STOMP frame on {@code /topic/supervisor/overview}, so the dashboard can render from a
 * single fetch and then stay current without a second document shape.
 */
public record SupervisorOverview(
        Instant generatedAt,
        int queueDepth,
        long oldestWaitSeconds,
        int availableAgents,
        int busyAgents,
        int offlineAgents,
        List<WaitingChatView> waiting,
        List<AgentView> agents) {
}
