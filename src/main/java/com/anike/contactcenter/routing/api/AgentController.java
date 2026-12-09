package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.service.AgentProvisioningService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentProvisioningService agentProvisioningService;

    public AgentController(AgentProvisioningService agentProvisioningService) {
        this.agentProvisioningService = agentProvisioningService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPERVISOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public AgentResponse provision(@Valid @RequestBody ProvisionAgentRequest request) {
        return agentProvisioningService.provision(request);
    }
}
