package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.auth.service.UserDirectory;
import com.anike.contactcenter.common.error.NotFoundException;
import com.anike.contactcenter.routing.api.AgentResponse;
import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.repository.AgentRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read side of an agent profile. The console needs its own capacity and skills to render
 * the header and the rail, and an agent is not allowed to read the supervisor roster.
 */
@Service
public class AgentQueryService {

    private final AgentRepository agentRepository;
    private final UserDirectory userDirectory;

    public AgentQueryService(AgentRepository agentRepository, UserDirectory userDirectory) {
        this.agentRepository = agentRepository;
        this.userDirectory = userDirectory;
    }

    @Transactional(readOnly = true)
    public AgentResponse self(UUID userId) {
        Agent agent = agentRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Agent profile not found"));
        UserDirectory.UserSummary account = userDirectory.summaries(List.of(userId)).get(userId);
        return AgentResponse.from(
                agent,
                account == null ? null : account.email(),
                account == null ? null : account.displayName());
    }
}
