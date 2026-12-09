package com.anike.contactcenter.presence;

import com.anike.contactcenter.routing.domain.AgentStatus;
import jakarta.validation.constraints.NotNull;

public record PresenceStatusRequest(@NotNull AgentStatus status) {
}
