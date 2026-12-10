package com.anike.contactcenter.chat.service;

import com.anike.contactcenter.chat.api.AssignmentNotification;
import com.anike.contactcenter.routing.event.ChatAssignedEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns a routing event into a STOMP push. AFTER_COMMIT is the important part: an
 * assignment that rolls back must not wake an agent.
 */
@Component
public class AssignmentPushListener {

    private final SimpMessagingTemplate messagingTemplate;

    public AssignmentPushListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAssigned(ChatAssignedEvent event) {
        messagingTemplate.convertAndSendToUser(
                event.agentUserId().toString(),
                "/queue/assignments",
                new AssignmentNotification(
                        event.chatId(), event.customerId(), event.assignedAt(), event.acceptDeadline()));
    }
}
