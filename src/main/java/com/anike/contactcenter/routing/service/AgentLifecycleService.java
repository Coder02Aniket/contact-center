package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.event.ChatRequeuedEvent;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Presence-driven agent transitions.
 *
 * <p>Lock order is chats first, then the agent row — the same order
 * {@link AssignmentService} takes. Two lifecycle calls for the same agent therefore can
 * only contend on rows they both want in the same sequence, which is what keeps this
 * deadlock-free rather than merely unlikely.
 *
 * <p>Capacity is released once per requeued chat. The chat row is locked before it is
 * requeued, so a concurrent close or accept sees the new WAITING state and cannot release
 * the same slot again.
 */
@Service
public class AgentLifecycleService implements AgentLifecycle {

    private final AgentRepository agentRepository;
    private final ChatSessionRepository chatRepository;
    private final ApplicationEventPublisher events;

    public AgentLifecycleService(
            AgentRepository agentRepository,
            ChatSessionRepository chatRepository,
            ApplicationEventPublisher events) {
        this.agentRepository = agentRepository;
        this.chatRepository = chatRepository;
        this.events = events;
    }

    @Override
    @Transactional
    public void markAvailable(UUID agentId) {
        agentRepository.updateStatusIf(agentId, AgentStatus.OFFLINE, AgentStatus.AVAILABLE);
    }

    @Override
    @Transactional
    public void setStatus(UUID agentId, AgentStatus status) {
        if (status == AgentStatus.OFFLINE) {
            takeOffline(agentId, ChatRequeuedEvent.Reason.AGENT_OFFLINE);
            return;
        }
        agentRepository.updateStatus(agentId, status);
    }

    @Override
    @Transactional
    public void markOffline(UUID agentId) {
        takeOffline(agentId, ChatRequeuedEvent.Reason.AGENT_OFFLINE);
    }

    @Override
    @Transactional
    public int resetPresence() {
        List<ChatSession> inProgress = chatRepository.claimAllInProgress();
        for (ChatSession chat : inProgress) {
            requeue(chat, ChatRequeuedEvent.Reason.STARTUP_RECONCILE);
        }
        agentRepository.updateAllStatus(AgentStatus.OFFLINE);
        return inProgress.size();
    }

    private void takeOffline(UUID agentId, ChatRequeuedEvent.Reason reason) {
        List<ChatSession> inProgress = chatRepository.claimInProgressForAgent(agentId);
        for (ChatSession chat : inProgress) {
            requeue(chat, reason);
        }
        agentRepository.updateStatus(agentId, AgentStatus.OFFLINE);
    }

    private void requeue(ChatSession chat, ChatRequeuedEvent.Reason reason) {
        UUID agentId = chat.getAssignedAgentId();
        chat.requeueFromAgent();
        if (agentId != null) {
            agentRepository.releaseCapacity(agentId);
        }
        events.publishEvent(new ChatRequeuedEvent(chat.getId(), chat.getCustomerId(), agentId, reason));
    }
}
