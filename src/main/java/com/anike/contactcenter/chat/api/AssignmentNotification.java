package com.anike.contactcenter.chat.api;

import java.time.Instant;
import java.util.UUID;

/**
 * What an agent receives on {@code /user/queue/assignments}. It is a pointer, not the
 * whole chat: the console fetches the chat through the REST endpoint, which already
 * applies the access rules.
 */
public record AssignmentNotification(UUID chatId, UUID customerId, Instant assignedAt) {
}
