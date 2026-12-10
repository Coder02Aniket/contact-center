package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.service.AgentProvisioningService;
import com.anike.contactcenter.routing.service.AgentQueryService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentProvisioningService agentProvisioningService;
    private final AgentQueryService agentQueryService;

    public AgentController(
            AgentProvisioningService agentProvisioningService, AgentQueryService agentQueryService) {
        this.agentProvisioningService = agentProvisioningService;
        this.agentQueryService = agentQueryService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('AGENT')")
    public AgentResponse me(@AuthenticationPrincipal Jwt jwt) {
        return agentQueryService.self(UUID.fromString(jwt.getSubject()));
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPERVISOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public AgentResponse provision(@Valid @RequestBody ProvisionAgentRequest request) {
        return agentProvisioningService.provision(request);
    }
}
