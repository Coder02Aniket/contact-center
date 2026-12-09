package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.routing.service.ChatSnapshot;
import java.util.UUID;

/**
 * The single place that decides who may read a transcript or add to it. Both the REST
 * endpoint and the STOMP controller call it, so the two entry points cannot drift.
 */
public interface ChatParticipantPolicy {

    /**
     * @return the chat, so callers that need its status do not load it a second time
     */
    ChatSnapshot requireParticipant(UUID chatId, UUID callerId, boolean supervisor);

    /**
     * Customer and assigned agent only. A supervisor may watch a chat but must not be
     * able to impersonate either side of it in the transcript.
     */
    void requireCanSend(ChatSnapshot chat, UUID callerId);
}
