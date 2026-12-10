package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.event.ChatAssignedEvent;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import com.anike.contactcenter.routing.strategy.AgentCandidate;
import com.anike.contactcenter.routing.strategy.RoutingStrategy;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Assigns one waiting chat per transaction.
 *
 * <p>Two independent guards make over-assignment impossible:
 * <ol>
 *   <li>{@code FOR UPDATE SKIP LOCKED} on the chat row guarantees two assigners never
 *       claim the same chat. The loser immediately gets the next chat instead of
 *       blocking.</li>
 *   <li>The conditional capacity UPDATE guarantees two assigners never take the last
 *       agent slot. A loser gets zero updated rows and tries the next candidate.</li>
 * </ol>
 *
 * <p>Both transactions take locks in the same order: one chat row, then one agent row.
 * Claimed chat rows are disjoint by construction, so the only possible contention is two
 * assigners on the same agent row, which is a short wait with no reverse edge. That is
 * what makes deadlock structurally impossible here rather than merely unlikely.
 *
 * <p>A chat no eligible agent can take is skipped for the rest of this call rather than
 * returned as the answer. The global queue is ordered by priority and age, but it is not
 * partitioned by skill, so stopping at the first unstaffable chat would let one
 * impossible skill block every chat behind it. Skipped chats stay WAITING and are
 * reconsidered on the next drain.
 */
@Service
public class AssignmentService {

    /**
     * Cap on how many unstaffable chats one assignment call will walk past. It keeps the
     * transaction and the number of row locks bounded; a queue larger than this is a
     * scale problem, not something to solve by holding locks longer.
     */
    private static final int MAX_CANDIDATES_SCANNED = 500;

    private final ChatSessionRepository chatRepository;
    private final AgentRepository agentRepository;
    private final RoutingStrategy routingStrategy;
    private final ApplicationEventPublisher events;
    private final AssignmentWindow assignmentWindow;
    private final Clock clock;

    public AssignmentService(
            ChatSessionRepository chatRepository,
            AgentRepository agentRepository,
            RoutingStrategy routingStrategy,
            ApplicationEventPublisher events,
            AssignmentWindow assignmentWindow,
            Clock clock) {
        this.chatRepository = chatRepository;
        this.agentRepository = agentRepository;
        this.routingStrategy = routingStrategy;
        this.events = events;
        this.assignmentWindow = assignmentWindow;
        this.clock = clock;
    }

    @Transactional
    public Optional<UUID> assignNextWaiting() {
        Set<UUID> unstaffable = new LinkedHashSet<>();
        while (unstaffable.size() < MAX_CANDIDATES_SCANNED) {
            Optional<ChatSession> claimed = unstaffable.isEmpty()
                    ? chatRepository.claimNextWaiting()
                    : chatRepository.claimNextWaitingExcluding(unstaffable);
            if (claimed.isEmpty()) {
                return Optional.empty();
            }
            ChatSession chat = claimed.get();
            if (tryAssign(chat)) {
                return Optional.of(chat.getId());
            }
            unstaffable.add(chat.getId());
        }
        return Optional.empty();
    }

    private boolean tryAssign(ChatSession chat) {
        UUID skillId = chat.requiredSkillId();
        List<Agent> eligible = skillId == null
                ? agentRepository.findEligible(AgentStatus.AVAILABLE)
                : agentRepository.findEligibleForSkill(AgentStatus.AVAILABLE, skillId);
        Map<UUID, Agent> agentsById =
                eligible.stream().collect(Collectors.toMap(Agent::getId, agent -> agent));
        List<AgentCandidate> ranked = routingStrategy.rank(
                eligible.stream().map(AgentCandidate::from).toList(), skillId);

        for (AgentCandidate candidate : ranked) {
            if (agentRepository.tryReserveCapacity(candidate.id()) == 1) {
                chat.assignTo(candidate.id(), clock.instant());
                Agent agent = agentsById.get(candidate.id());
                // Published inside the transaction; the listener runs after commit so a
                // rollback never pushes a push for an assignment that did not happen.
                events.publishEvent(new ChatAssignedEvent(
                        chat.getId(),
                        agent.getId(),
                        agent.getUserId(),
                        chat.getCustomerId(),
                        chat.getAssignedAt(),
                        assignmentWindow.deadlineFor(chat.getAssignedAt())));
                return true;
            }
        }
        return false;
    }
}
