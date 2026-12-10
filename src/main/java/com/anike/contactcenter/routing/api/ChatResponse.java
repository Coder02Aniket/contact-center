package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * @param acceptDeadline absolute instant by which the assigned agent must accept, present
 *                       only while the chat is ASSIGNED. The console draws its countdown
 *                       from this value, never from a hard-coded timeout.
 */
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
        Instant acceptDeadline,
        Instant acceptedAt,
        Instant closedAt) {

    public static ChatResponse from(ChatSession chat, Instant acceptDeadline) {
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
                acceptDeadline,
                chat.getAcceptedAt(),
                chat.getClosedAt());
    }
}
