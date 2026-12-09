package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.service.AccountProvisioningService;
import com.anike.contactcenter.auth.service.AccountProvisioningService.ProvisionedAccount;
import com.anike.contactcenter.routing.api.AgentResponse;
import com.anike.contactcenter.routing.api.ProvisionAgentRequest;
import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.Skill;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.SkillRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgentProvisioningService {

    private final AccountProvisioningService accountProvisioningService;
    private final AgentRepository agentRepository;
    private final SkillRepository skillRepository;

    public AgentProvisioningService(
            AccountProvisioningService accountProvisioningService,
            AgentRepository agentRepository,
            SkillRepository skillRepository) {
        this.accountProvisioningService = accountProvisioningService;
        this.agentRepository = agentRepository;
        this.skillRepository = skillRepository;
    }

    @Transactional
    public AgentResponse provision(ProvisionAgentRequest request) {
        ProvisionedAccount account =
                accountProvisioningService.createUser(
                        request.email(), request.password(), Role.AGENT, request.displayName());
        Agent agent = Agent.provision(account.id(), request.capacity(), resolveSkills(request.skills()));
        agentRepository.save(agent);
        return AgentResponse.from(agent, account.email(), account.displayName());
    }

    /**
     * Skills are created on demand so a supervisor can provision an agent with a new
     * skill in one call. The insert is ON CONFLICT DO NOTHING because the unique index
     * is case-insensitive and two provisioners may race on the same name.
     */
    private Set<Skill> resolveSkills(List<String> names) {
        Set<Skill> skills = new LinkedHashSet<>();
        for (String name : names) {
            String trimmed = name.trim();
            skillRepository.insertIfAbsent(UUID.randomUUID(), trimmed);
            skills.add(skillRepository.findByNameIgnoreCase(trimmed)
                    .orElseThrow(() -> new IllegalStateException("Skill disappeared during provisioning: " + trimmed)));
        }
        return skills;
    }
}
