package com.anike.contactcenter.chat.api;

import com.anike.contactcenter.chat.domain.Message;
import java.time.Instant;
import java.util.UUID;

public record MessageResponse(UUID id, UUID chatId, UUID senderId, String body, Instant createdAt) {

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getChatId(),
                message.getSenderId(),
                message.getBody(),
                message.getCreatedAt());
    }
}
