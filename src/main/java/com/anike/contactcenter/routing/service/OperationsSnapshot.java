package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.AgentStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One consistent read of the routing tables, taken in a single transaction so queue depth
 * and agent states describe the same instant.
 */
public record OperationsSnapshot(List<WaitingChat> waiting, List<AgentRosterEntry> agents) {

    public record WaitingChat(UUID chatId, String requiredSkill, int priority, Instant createdAt) {
    }

    public record AgentRosterEntry(
            UUID agentId,
            UUID userId,
            AgentStatus status,
            int capacity,
            int activeChats,
            List<String> skills) {
    }
}
