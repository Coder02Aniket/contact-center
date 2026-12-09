package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.common.error.ConflictException;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.service.AgentDirectory;
import com.anike.contactcenter.routing.service.ChatDirectory;
import com.anike.contactcenter.routing.service.ChatSnapshot;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class RoutingChatParticipantPolicy implements ChatParticipantPolicy {

    private final ChatDirectory chatDirectory;
    private final AgentDirectory agentDirectory;

    public RoutingChatParticipantPolicy(ChatDirectory chatDirectory, AgentDirectory agentDirectory) {
        this.chatDirectory = chatDirectory;
        this.agentDirectory = agentDirectory;
    }

    @Override
    public ChatSnapshot requireParticipant(UUID chatId, UUID callerId, boolean supervisor) {
        ChatSnapshot chat = chatDirectory.require(chatId);
        if (supervisor || chat.customerId().equals(callerId) || isAssignedAgent(chat, callerId)) {
            return chat;
        }
        throw new AccessDeniedException("This chat belongs to another user");
    }

    @Override
    public void requireCanSend(ChatSnapshot chat, UUID callerId) {
        boolean customer = chat.customerId().equals(callerId);
        if (!customer && !isAssignedAgent(chat, callerId)) {
            throw new AccessDeniedException("Only the participants of a chat can send messages");
        }
        if (chat.status() != ChatStatus.ASSIGNED && chat.status() != ChatStatus.ACTIVE) {
            throw new ConflictException("Chat is not open for messages");
        }
    }

    private boolean isAssignedAgent(ChatSnapshot chat, UUID callerId) {
        UUID agentId = chat.assignedAgentId();
        if (agentId == null) {
            return false;
        }
        return agentDirectory.agentIdForUser(callerId).filter(agentId::equals).isPresent();
    }
}
