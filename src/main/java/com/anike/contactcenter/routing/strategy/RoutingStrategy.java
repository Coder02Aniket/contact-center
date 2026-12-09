package com.anike.contactcenter.routing.strategy;

import java.util.List;
import java.util.UUID;

/**
 * Decides which agents may take a chat and in what order. Pure: no persistence, no
 * clock, no side effects, so every ordering rule is directly testable.
 */
public interface RoutingStrategy {

    /**
     * @param candidates       agents the repository considered, possibly including ones
     *                         that must be filtered out
     * @param requiredSkillId  the skill the chat needs, or null when any skill is fine
     * @return eligible agents, best first; empty when nothing qualifies
     */
    List<AgentCandidate> rank(List<AgentCandidate> candidates, UUID requiredSkillId);
}
