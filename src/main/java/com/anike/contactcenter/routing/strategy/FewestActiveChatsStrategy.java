package com.anike.contactcenter.routing.strategy;

import com.anike.contactcenter.routing.domain.AgentStatus;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Default policy: an available agent with the matching skill who is furthest from
 * capacity goes first. Ties are broken by who has been on the floor longest, then by id,
 * so the order is total and two assigners rank the same set identically.
 */
@Component
public class FewestActiveChatsStrategy implements RoutingStrategy {

    private static final Comparator<AgentCandidate> BEST_FIRST =
            Comparator.comparingInt(AgentCandidate::activeChats)
                    .thenComparing(AgentCandidate::createdAt)
                    .thenComparing(AgentCandidate::id);

    @Override
    public List<AgentCandidate> rank(List<AgentCandidate> candidates, UUID requiredSkillId) {
        return candidates.stream()
                .filter(candidate -> candidate.status() == AgentStatus.AVAILABLE)
                .filter(candidate -> candidate.activeChats() < candidate.capacity())
                .filter(candidate -> requiredSkillId == null || candidate.skillIds().contains(requiredSkillId))
                .sorted(BEST_FIRST)
                .toList();
    }
}
