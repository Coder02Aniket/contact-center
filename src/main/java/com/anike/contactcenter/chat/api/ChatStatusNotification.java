package com.anike.contactcenter.chat.api;

import com.anike.contactcenter.routing.domain.ChatStatus;
import java.util.UUID;

/**
 * A state change a transcript subscriber must see. Requeueing is the important one: the
 * customer should watch the chat go back to WAITING instead of quietly talking to nobody.
 */
public record ChatStatusNotification(UUID chatId, ChatStatus status, String reason) {
}
