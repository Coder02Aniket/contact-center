package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.repository.AgentRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgentDirectoryService implements AgentDirectory {

    private final AgentRepository agentRepository;

    public AgentDirectoryService(AgentRepository agentRepository) {
        this.agentRepository = agentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> agentIdForUser(UUID userId) {
        return agentRepository.findByUserId(userId).map(Agent::getId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> agentUserId(UUID agentId) {
        return agentRepository.findById(agentId).map(Agent::getUserId);
    }
}
