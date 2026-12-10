package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.common.error.ConflictException;
import com.anike.contactcenter.common.error.NotFoundException;
import com.anike.contactcenter.routing.api.ChatResponse;
import com.anike.contactcenter.routing.api.CreateChatRequest;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.domain.Skill;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import com.anike.contactcenter.routing.repository.SkillRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The persistence-facing half of chat handling. Every method owns a transaction so the
 * orchestrating ChatService can commit a creation before attempting assignment, and can
 * commit an assignment before draining the next one.
 */
@Service
public class ChatDataService {

    private final ChatSessionRepository chatRepository;
    private final AgentRepository agentRepository;
    private final SkillRepository skillRepository;
    private final ChatAccessPolicy accessPolicy;
    private final AssignmentWindow assignmentWindow;
    private final Clock clock;

    public ChatDataService(
            ChatSessionRepository chatRepository,
            AgentRepository agentRepository,
            SkillRepository skillRepository,
            ChatAccessPolicy accessPolicy,
            AssignmentWindow assignmentWindow,
            Clock clock) {
        this.chatRepository = chatRepository;
        this.agentRepository = agentRepository;
        this.skillRepository = skillRepository;
        this.accessPolicy = accessPolicy;
        this.assignmentWindow = assignmentWindow;
        this.clock = clock;
    }

    @Transactional
    public UUID createWaiting(UUID customerId, CreateChatRequest request) {
        Skill skill = resolveSkill(request.requiredSkill());
        int priority = request.priority() == null ? 3 : request.priority();
        ChatSession chat = ChatSession.create(customerId, null, skill, priority);
        chatRepository.save(chat);
        return chat.getId();
    }

    @Transactional
    public ChatResponse accept(UUID callerId, UUID chatId) {
        ChatSession chat = lock(chatId);
        UUID agentId = accessPolicy.requireAgentId(callerId);
        if (chat.getStatus() != ChatStatus.ASSIGNED) {
            throw new ConflictException("Chat is not awaiting acceptance");
        }
        if (!agentId.equals(chat.getAssignedAgentId())) {
            throw new AccessDeniedException("This chat is assigned to another agent");
        }
        chat.accept(clock.instant());
        return view(chat);
    }

    /**
     * Closes a waiting, assigned or active chat. Capacity is released only when the chat
     * was actually holding a slot; locking the chat row first means a concurrent second
     * close sees CLOSED and does not decrement the agent twice.
     */
    @Transactional
    public ChatResponse close(UUID callerId, boolean supervisor, UUID chatId) {
        ChatSession chat = lock(chatId);
        accessPolicy.requireView(chat, callerId, supervisor);
        if (chat.getStatus() == ChatStatus.CLOSED) {
            throw new ConflictException("Chat is already closed");
        }
        boolean heldSlot = chat.isInProgress();
        UUID agentId = chat.getAssignedAgentId();
        chat.close(clock.instant());
        if (heldSlot && agentId != null) {
            agentRepository.releaseCapacity(agentId);
        }
        return view(chat);
    }

    @Transactional(readOnly = true)
    public ChatResponse get(UUID chatId, UUID callerId, boolean supervisor) {
        ChatSession chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new NotFoundException("Chat not found"));
        accessPolicy.requireView(chat, callerId, supervisor);
        return view(chat);
    }

    @Transactional(readOnly = true)
    public List<ChatResponse> waiting() {
        return chatRepository.findByStatusOrderByPriorityAscCreatedAtAsc(ChatStatus.WAITING).stream()
                .map(this::view)
                .toList();
    }

    /**
     * Everything an agent currently holds, accepted or not. Ordered by creation so the
     * console rail is stable across refreshes.
     */
    @Transactional(readOnly = true)
    public List<ChatResponse> mine(UUID callerId) {
        UUID agentId = accessPolicy.requireAgentId(callerId);
        return chatRepository
                .findByAssignedAgentIdAndStatusInOrderByCreatedAtAsc(
                        agentId, List.of(ChatStatus.ASSIGNED, ChatStatus.ACTIVE))
                .stream()
                .map(this::view)
                .toList();
    }

    private ChatResponse view(ChatSession chat) {
        Instant deadline = chat.getStatus() == ChatStatus.ASSIGNED
                ? assignmentWindow.deadlineFor(chat.getAssignedAt())
                : null;
        return ChatResponse.from(chat, deadline);
    }

    private ChatSession lock(UUID chatId) {
        return chatRepository.findByIdForUpdate(chatId)
                .orElseThrow(() -> new NotFoundException("Chat not found"));
    }

    /**
     * A customer may only ask for a skill that exists. Silently accepting a typo would
     * create a chat that can never match an agent, which looks like a routing bug.
     */
    private Skill resolveSkill(String requiredSkill) {
        if (requiredSkill == null || requiredSkill.isBlank()) {
            return null;
        }
        String trimmed = requiredSkill.trim();
        return skillRepository.findByNameIgnoreCase(trimmed)
                .orElseThrow(() -> new NotFoundException("Unknown skill: " + trimmed));
    }
}
