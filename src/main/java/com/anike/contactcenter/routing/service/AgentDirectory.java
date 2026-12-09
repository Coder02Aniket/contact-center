package com.anike.contactcenter.routing.service;

import java.util.Optional;
import java.util.UUID;

/**
 * Translates between an account id and an agent profile id. Chat and presence need this
 * mapping to answer "is this caller the agent handling the chat" without touching the
 * agent table themselves.
 */
public interface AgentDirectory {

    Optional<UUID> agentIdForUser(UUID userId);

    Optional<UUID> agentUserId(UUID agentId);
}
