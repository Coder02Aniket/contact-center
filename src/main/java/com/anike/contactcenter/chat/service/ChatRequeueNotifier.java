package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.chat.api.ChatStatusNotification;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.event.ChatRequeuedEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Pushes the new WAITING state to everyone watching the chat. AFTER_COMMIT because a
 * requeue that rolls back must not move the customer's screen.
 */
@Component
public class ChatRequeueNotifier {

    private final SimpMessagingTemplate messagingTemplate;

    public ChatRequeueNotifier(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRequeued(ChatRequeuedEvent event) {
        messagingTemplate.convertAndSend(
                "/topic/chat/" + event.chatId(),
                new ChatStatusNotification(event.chatId(), ChatStatus.WAITING, event.reason().name()));
    }
}
