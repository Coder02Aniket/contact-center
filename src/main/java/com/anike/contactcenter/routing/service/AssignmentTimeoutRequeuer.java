package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.event.ChatRequeuedEvent;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Returns unaccepted assignments to the queue. A transaction of its own because the
 * sweep must commit the requeue before the next assignment attempt reads the queue.
 *
 * <p>The cutoff is passed in rather than read from the clock so tests can move time
 * instead of sleeping. The scheduled caller supplies the real clock.
 */
@Service
public class AssignmentTimeoutRequeuer {

    private final ChatSessionRepository chatRepository;
    private final AgentRepository agentRepository;
    private final ApplicationEventPublisher events;
    private final Duration assignmentTimeout;

    public AssignmentTimeoutRequeuer(
            ChatSessionRepository chatRepository,
            AgentRepository agentRepository,
            ApplicationEventPublisher events,
            @Value("${app.routing.assignment-timeout:20s}") Duration assignmentTimeout) {
        if (assignmentTimeout.isZero() || assignmentTimeout.isNegative()) {
            throw new IllegalArgumentException("assignment-timeout must be positive");
        }
        this.chatRepository = chatRepository;
        this.agentRepository = agentRepository;
        this.events = events;
        this.assignmentTimeout = assignmentTimeout;
    }

    /**
     * @return how many assignments were returned to the queue
     */
    @Transactional
    public int requeueExpired(Instant now) {
        List<ChatSession> expired = chatRepository.claimExpiredAssignments(now.minus(assignmentTimeout));
        for (ChatSession chat : expired) {
            UUID agentId = chat.getAssignedAgentId();
            chat.requeue();
            if (agentId != null) {
                agentRepository.releaseCapacity(agentId);
            }
            events.publishEvent(new ChatRequeuedEvent(
                    chat.getId(), chat.getCustomerId(), agentId, ChatRequeuedEvent.Reason.TIMEOUT));
        }
        return expired.size();
    }
}
