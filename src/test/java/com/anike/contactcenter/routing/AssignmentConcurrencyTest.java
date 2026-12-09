package com.anike.contactcenter.routing;

import static org.assertj.core.api.Assertions.assertThat;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * The test the whole design exists for. Each iteration creates more chats than the agents
 * can hold, then lets eight threads fight over the queue. The invariants that must hold
 * on every run:
 *
 * <ul>
 *   <li>exactly the available capacity is assigned — no chat is lost and none is
 *       assigned twice</li>
 *   <li>the sum of reserved slots equals the number of assigned chats, which is the only
 *       way a double assignment could show up given one assigned_agent_id column</li>
 *   <li>no agent ever exceeds its capacity</li>
 * </ul>
 */
class AssignmentConcurrencyTest extends RoutingTestSupport {

    private static final int ITERATIONS = 20;
    private static final int AGENTS_PER_ITERATION = 3;
    private static final int CAPACITY_PER_AGENT = 2;
    private static final int CHATS_PER_ITERATION = 10;
    private static final int THREADS = 8;

    @Test
    void concurrentAssignmentsNeverDoubleAssignOrExceedCapacity() throws Exception {
        Customer customer = newCustomer();

        for (int iteration = 0; iteration < ITERATIONS; iteration++) {
            resetRoutingState();

            String skill = "Concurrency-" + UUID.randomUUID();
            List<UUID> agentIds = new ArrayList<>();
            for (int i = 0; i < AGENTS_PER_ITERATION; i++) {
                agentIds.add(availableAgent(skill, CAPACITY_PER_AGENT).id());
            }

            List<UUID> chatIds = new ArrayList<>();
            for (int i = 0; i < CHATS_PER_ITERATION; i++) {
                chatIds.add(createWaitingChatDirectly(customer.id(), skill));
            }

            drainConcurrently();

            List<ChatSession> chats = chatSessionRepository.findAllById(chatIds);
            long assigned = chats.stream().filter(chat -> chat.getStatus() == ChatStatus.ASSIGNED).count();
            long waiting = chats.stream().filter(chat -> chat.getStatus() == ChatStatus.WAITING).count();
            List<Agent> agents = agentRepository.findAllById(agentIds);
            int reserved = agents.stream().mapToInt(Agent::getActiveChats).sum();

            int expectedAssigned = AGENTS_PER_ITERATION * CAPACITY_PER_AGENT;
            assertThat(chats).as("iteration %d: all chats survive", iteration).hasSize(CHATS_PER_ITERATION);
            assertThat(assigned).as("iteration %d: assigned", iteration).isEqualTo(expectedAssigned);
            assertThat(waiting).as("iteration %d: waiting", iteration)
                    .isEqualTo(CHATS_PER_ITERATION - expectedAssigned);
            assertThat(reserved).as("iteration %d: reserved slots equal assigned chats", iteration)
                    .isEqualTo((int) assigned);
            assertThat(agents).as("iteration %d: capacity is never exceeded", iteration)
                    .allSatisfy(agent -> assertThat(agent.getActiveChats())
                            .isLessThanOrEqualTo(agent.getCapacity()));
            assertThat(chats.stream().filter(chat -> chat.getStatus() == ChatStatus.ASSIGNED))
                    .as("iteration %d: only this iteration's agents receive chats", iteration)
                    .allSatisfy(chat -> assertThat(agentIds).contains(chat.getAssignedAgentId()));
        }
    }

    private void drainConcurrently() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < THREADS; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    // Bounded: there are only CHATS_PER_ITERATION chats, and a thread
                    // stops as soon as the queue has nothing it can assign.
                    for (int attempt = 0; attempt < CHATS_PER_ITERATION; attempt++) {
                        if (assignmentService.assignNextWaiting().isEmpty()) {
                            break;
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(60, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        }
    }
}
