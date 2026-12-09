package com.anike.contactcenter.routing.strategy;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.domain.Skill;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The routing decision only needs these fields, so it is a record rather than a JPA
 * entity. That keeps RoutingStrategy pure and unit-testable without a database.
 */
public record AgentCandidate(
        UUID id,
        AgentStatus status,
        Set<UUID> skillIds,
        int activeChats,
        int capacity,
        Instant createdAt) {

    public static AgentCandidate from(Agent agent) {
        Set<UUID> skillIds = agent.getSkills().stream()
                .map(Skill::getId)
                .collect(Collectors.toUnmodifiableSet());
        return new AgentCandidate(
                agent.getId(), agent.getStatus(), skillIds, agent.getActiveChats(),
                agent.getCapacity(), agent.getCreatedAt());
    }
}
