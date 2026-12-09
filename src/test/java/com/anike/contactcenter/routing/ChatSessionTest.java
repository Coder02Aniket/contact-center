package com.anike.contactcenter.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.domain.Skill;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatSessionTest {

    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final UUID AGENT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void aNewChatIsWaitingAndUnassigned() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, Skill.named("Billing"), 2);

        assertThat(chat.getStatus()).isEqualTo(ChatStatus.WAITING);
        assertThat(chat.getCustomerId()).isEqualTo(CUSTOMER);
        assertThat(chat.getPriority()).isEqualTo(2);
        assertThat(chat.getRequiredSkill().getName()).isEqualTo("Billing");
        assertThat(chat.getAssignedAgentId()).isNull();
        assertThat(chat.getCreatedAt()).isNull();
        assertThat(chat.isInProgress()).isFalse();
    }

    @Test
    void assignmentThenAcceptanceMovesThroughTheLifecycle() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);

        chat.assignTo(AGENT, NOW);
        assertThat(chat.getStatus()).isEqualTo(ChatStatus.ASSIGNED);
        assertThat(chat.getAssignedAgentId()).isEqualTo(AGENT);
        assertThat(chat.getAssignedAt()).isEqualTo(NOW);
        assertThat(chat.isInProgress()).isTrue();

        Instant acceptedAt = NOW.plusSeconds(10);
        chat.accept(acceptedAt);
        assertThat(chat.getStatus()).isEqualTo(ChatStatus.ACTIVE);
        assertThat(chat.getAcceptedAt()).isEqualTo(acceptedAt);
    }

    @Test
    void requeuingClearsTheAssignmentAndTheTimeoutWindow() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);
        chat.assignTo(AGENT, NOW);

        chat.requeue();

        assertThat(chat.getStatus()).isEqualTo(ChatStatus.WAITING);
        assertThat(chat.getAssignedAgentId()).isNull();
        assertThat(chat.getAssignedAt()).isNull();
        assertThat(chat.isInProgress()).isFalse();
    }

    @Test
    void closingRecordsTheTimestampAndKeepsTheHandler() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);
        chat.assignTo(AGENT, NOW);
        chat.accept(NOW.plusSeconds(5));

        Instant closedAt = NOW.plusSeconds(60);
        chat.close(closedAt);

        assertThat(chat.getStatus()).isEqualTo(ChatStatus.CLOSED);
        assertThat(chat.getClosedAt()).isEqualTo(closedAt);
        assertThat(chat.getAssignedAgentId()).isEqualTo(AGENT);
    }

    @Test
    void onlyAWaitingChatCanBeAssigned() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);
        chat.assignTo(AGENT, NOW);

        assertThatThrownBy(() -> chat.assignTo(UUID.randomUUID(), NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("waiting");
    }

    @Test
    void onlyAnAssignedChatCanBeAccepted() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);

        assertThatThrownBy(() -> chat.accept(NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("assigned");
    }

    @Test
    void onlyAnAssignedChatCanBeRequeued() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);

        assertThatThrownBy(chat::requeue)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("assigned");
    }

    @Test
    void closingTwiceIsRejected() {
        ChatSession chat = ChatSession.create(CUSTOMER, null, null, 3);
        chat.close(NOW);

        assertThatThrownBy(() -> chat.close(NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already closed");
    }

    @Test
    void priorityMustBeWithinTheSchemaRange() {
        assertThatThrownBy(() -> ChatSession.create(CUSTOMER, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ChatSession.create(CUSTOMER, null, null, 6))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
