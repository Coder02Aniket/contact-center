package com.anike.contactcenter.routing;

import static org.assertj.core.api.Assertions.assertThat;

import com.anike.contactcenter.routing.domain.ChatStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AssignmentTimeoutTest extends RoutingTestSupport {

    @BeforeEach
    void reset() {
        resetRoutingState();
    }

    @Test
    void anExpiredAssignmentReturnsToTheQueueAndFreesTheSlot() throws Exception {
        String skill = "Timeout-" + UUID.randomUUID();
        AgentAccount agent = availableAgent(skill, 2);
        Customer customer = newCustomer();
        UUID chatId = createChat(customer.token(), skill, 1);

        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.ASSIGNED);
        assertThat(activeChats(agent.id())).isEqualTo(1);

        int requeued = timeoutRequeuer.requeueExpired(Instant.now().plusSeconds(60));

        assertThat(requeued).isEqualTo(1);
        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.WAITING);
        assertThat(activeChats(agent.id())).isZero();

        var chat = chatSessionRepository.findById(chatId).orElseThrow();
        assertThat(chat.getAssignedAgentId()).isNull();
        assertThat(chat.getAssignedAt()).isNull();

        // The freed slot makes the same chat immediately assignable again.
        assertThat(assignmentService.assignNextWaiting()).contains(chatId);
        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.ASSIGNED);
        assertThat(activeChats(agent.id())).isEqualTo(1);
    }

    @Test
    void anAssignmentInsideTheTimeoutWindowIsLeftAlone() throws Exception {
        String skill = "Fresh-" + UUID.randomUUID();
        AgentAccount agent = availableAgent(skill, 1);
        Customer customer = newCustomer();
        UUID chatId = createChat(customer.token(), skill, 1);

        int requeued = timeoutRequeuer.requeueExpired(Instant.now());

        assertThat(requeued).isZero();
        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.ASSIGNED);
        assertThat(activeChats(agent.id())).isEqualTo(1);
    }
}
