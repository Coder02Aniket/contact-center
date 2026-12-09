package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.domain.Skill;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperationsDirectoryService implements OperationsDirectory {

    private final ChatSessionRepository chatRepository;
    private final AgentRepository agentRepository;

    public OperationsDirectoryService(
            ChatSessionRepository chatRepository, AgentRepository agentRepository) {
        this.chatRepository = chatRepository;
        this.agentRepository = agentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public OperationsSnapshot snapshot() {
        List<OperationsSnapshot.WaitingChat> waiting =
                chatRepository.findByStatusOrderByPriorityAscCreatedAtAsc(ChatStatus.WAITING).stream()
                        .map(OperationsDirectoryService::toWaiting)
                        .toList();
        List<OperationsSnapshot.AgentRosterEntry> agents =
                agentRepository.findAllWithSkills().stream()
                        .map(OperationsDirectoryService::toRosterEntry)
                        .toList();
        return new OperationsSnapshot(waiting, agents);
    }

    private static OperationsSnapshot.WaitingChat toWaiting(ChatSession chat) {
        Skill skill = chat.getRequiredSkill();
        return new OperationsSnapshot.WaitingChat(
                chat.getId(),
                skill == null ? null : skill.getName(),
                chat.getPriority(),
                chat.getCreatedAt());
    }

    private static OperationsSnapshot.AgentRosterEntry toRosterEntry(Agent agent) {
        List<String> skills = agent.getSkills().stream()
                .map(Skill::getName)
                .sorted(Comparator.naturalOrder())
                .toList();
        return new OperationsSnapshot.AgentRosterEntry(
                agent.getId(), agent.getUserId(), agent.getStatus(), agent.getCapacity(), agent.getActiveChats(), skills);
    }
}
