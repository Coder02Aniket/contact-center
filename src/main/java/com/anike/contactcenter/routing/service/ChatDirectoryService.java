package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.common.error.NotFoundException;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatDirectoryService implements ChatDirectory {

    private final ChatSessionRepository chatRepository;

    public ChatDirectoryService(ChatSessionRepository chatRepository) {
        this.chatRepository = chatRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ChatSnapshot require(UUID chatId) {
        ChatSession chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new NotFoundException("Chat not found"));
        return new ChatSnapshot(
                chat.getId(), chat.getCustomerId(), chat.getAssignedAgentId(), chat.getStatus());
    }
}
