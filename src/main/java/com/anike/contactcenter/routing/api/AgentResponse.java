package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.domain.Skill;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record AgentResponse(
        UUID id,
        UUID userId,
        String email,
        String displayName,
        AgentStatus status,
        int capacity,
        List<String> skills) {

    public static AgentResponse from(Agent agent, String email, String displayName) {
        List<String> skillNames = agent.getSkills().stream()
                .map(Skill::getName)
                .sorted(Comparator.naturalOrder())
                .toList();
        return new AgentResponse(
                agent.getId(), agent.getUserId(), email, displayName, agent.getStatus(), agent.getCapacity(), skillNames);
    }
}
