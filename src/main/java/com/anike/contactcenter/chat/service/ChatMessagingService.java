package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.chat.api.MessageResponse;
import com.anike.contactcenter.chat.api.SendMessageRequest;
import com.anike.contactcenter.routing.service.ChatSnapshot;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Authorization first, then persistence. Kept separate from the transport controller so
 * the REST and STOMP entry points share exactly one rule set.
 */
@Service
public class ChatMessagingService {

    private final ChatParticipantPolicy participantPolicy;
    private final MessageStore messageStore;

    public ChatMessagingService(ChatParticipantPolicy participantPolicy, MessageStore messageStore) {
        this.participantPolicy = participantPolicy;
        this.messageStore = messageStore;
    }

    public MessageResponse send(UUID callerId, boolean supervisor, SendMessageRequest request) {
        ChatSnapshot chat = participantPolicy.requireParticipant(request.chatId(), callerId, supervisor);
        participantPolicy.requireCanSend(chat, callerId);
        return messageStore.append(request.chatId(), callerId, request.body());
    }
}
