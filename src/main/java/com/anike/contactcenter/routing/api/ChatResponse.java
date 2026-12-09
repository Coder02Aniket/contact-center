package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import java.time.Instant;
import java.util.UUID;

public record ChatResponse(
        UUID id,
        UUID customerId,
        UUID queueId,
        String requiredSkill,
        int priority,
        ChatStatus status,
        UUID assignedAgentId,
        Instant createdAt,
        Instant assignedAt,
        Instant acceptedAt,
        Instant closedAt) {

    public static ChatResponse from(ChatSession chat) {
        return new ChatResponse(
                chat.getId(),
                chat.getCustomerId(),
                chat.getQueueId(),
                chat.getRequiredSkill() == null ? null : chat.getRequiredSkill().getName(),
                chat.getPriority(),
                chat.getStatus(),
                chat.getAssignedAgentId(),
                chat.getCreatedAt(),
                chat.getAssignedAt(),
                chat.getAcceptedAt(),
                chat.getClosedAt());
    }
}
