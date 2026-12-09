package com.anike.contactcenter.supervisor.api;

import com.anike.contactcenter.routing.domain.AgentStatus;
import java.util.List;
import java.util.UUID;

public record AgentView(
        UUID agentId,
        UUID userId,
        String displayName,
        String email,
        AgentStatus status,
        int capacity,
        int activeChats,
        List<String> skills) {
}
