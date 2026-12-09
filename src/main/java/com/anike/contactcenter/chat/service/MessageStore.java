package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.chat.api.MessageResponse;
import java.util.List;
import java.util.UUID;

/**
 * The chat module's persistence contract. It knows nothing about who is allowed to
 * call it: authorization happens through {@link ChatParticipantPolicy} before a caller
 * reaches this interface.
 */
public interface MessageStore {

    MessageResponse append(UUID chatId, UUID senderId, String body);

    List<MessageResponse> history(UUID chatId);
}
