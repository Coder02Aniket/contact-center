package com.anike.contactcenter.chat.api;

import java.time.Instant;
import java.util.UUID;

/**
 * What an agent receives on {@code /user/queue/assignments}. It is a pointer, not the
 * whole chat: the console fetches the chat through the REST endpoint, which already
 * applies the access rules.
 *
 * <p>The deadline is absolute rather than a duration, so a console that reconnects mid
 * window still draws the true remaining time instead of restarting the countdown.
 */
public record AssignmentNotification(UUID chatId, UUID customerId, Instant assignedAt, Instant acceptDeadline) {
}
