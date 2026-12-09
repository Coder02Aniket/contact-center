package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.repository.AgentRepository;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Every chat read or state change goes through here, so ownership rules exist in one
 * place instead of being re-derived in each endpoint.
 */
@Component
public class ChatAccessPolicy {

    private final AgentRepository agentRepository;

    public ChatAccessPolicy(AgentRepository agentRepository) {
        this.agentRepository = agentRepository;
    }

    /**
     * Supervisors see every chat. A customer sees only their own. An agent sees only the
     * chat currently assigned to them.
     */
    public void requireView(ChatSession chat, UUID callerId, boolean supervisor) {
        if (supervisor) {
            return;
        }
        if (chat.getCustomerId().equals(callerId)) {
            return;
        }
        UUID agentId = agentRepository.findByUserId(callerId).map(Agent::getId).orElse(null);
        if (agentId != null && agentId.equals(chat.getAssignedAgentId())) {
            return;
        }
        throw new AccessDeniedException("This chat belongs to another user");
    }

    /**
     * The agent profile id for a caller known to hold the AGENT role. A missing profile
     * means the account and the agent table have diverged, which is a permission
     * problem, not a 404 the caller can act on.
     */
    public UUID requireAgentId(UUID userId) {
        return agentRepository.findByUserId(userId)
                .map(Agent::getId)
                .orElseThrow(() -> new AccessDeniedException("No agent profile is linked to this account"));
    }
}
