package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.chat.api.MessageResponse;
import com.anike.contactcenter.chat.domain.Message;
import com.anike.contactcenter.chat.repository.MessageRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JpaMessageStore implements MessageStore {

    private final MessageRepository messageRepository;
    private final Clock clock;

    public JpaMessageStore(MessageRepository messageRepository, Clock clock) {
        this.messageRepository = messageRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public MessageResponse append(UUID chatId, UUID senderId, String body) {
        Message message = Message.create(chatId, senderId, body, clock.instant());
        messageRepository.save(message);
        return MessageResponse.from(message);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageResponse> history(UUID chatId) {
        return messageRepository.findByChatIdOrderByCreatedAtAscIdAsc(chatId).stream()
                .map(MessageResponse::from)
                .toList();
    }
}
