package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.ChatStatus;
import java.util.UUID;

/**
 * The only view of a chat that another module is allowed to see. It carries exactly the
 * fields the participant check and the transcript need, so the chat module never has to
 * import the routing entity or repository.
 */
public record ChatSnapshot(UUID id, UUID customerId, UUID assignedAgentId, ChatStatus status) {
}
