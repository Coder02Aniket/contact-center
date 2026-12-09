package com.anike.contactcenter.routing.strategy;

import static org.assertj.core.api.Assertions.assertThat;

import com.anike.contactcenter.routing.domain.AgentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FewestActiveChatsStrategyTest {

    private static final Instant EARLY = Instant.parse("2026-01-01T09:00:00Z");
    private static final Instant LATE = Instant.parse("2026-01-02T09:00:00Z");
    private static final UUID SKILL = UUID.randomUUID();

    private final FewestActiveChatsStrategy strategy = new FewestActiveChatsStrategy();

    @Test
    void returnsEmptyWhenThereAreNoCandidates() {
        assertThat(strategy.rank(List.of(), SKILL)).isEmpty();
        assertThat(strategy.rank(List.of(), null)).isEmpty();
    }

    @Test
    void excludesAgentsWithoutTheRequiredSkill() {
        AgentCandidate otherSkill = candidate(AgentStatus.AVAILABLE, 0, 3, EARLY, UUID.randomUUID());
        AgentCandidate matching = candidate(AgentStatus.AVAILABLE, 0, 3, EARLY, SKILL);

        assertThat(strategy.rank(List.of(otherSkill, matching), SKILL))
                .extracting(AgentCandidate::id)
                .containsExactly(matching.id());
    }

    @Test
    void acceptsAnyAvailableAgentWhenNoSkillIsRequired() {
        AgentCandidate first = candidate(AgentStatus.AVAILABLE, 1, 3, EARLY, UUID.randomUUID());
        AgentCandidate second = candidate(AgentStatus.AVAILABLE, 0, 3, EARLY, UUID.randomUUID());

        assertThat(strategy.rank(List.of(first, second), null))
                .extracting(AgentCandidate::id)
                .containsExactly(second.id(), first.id());
    }

    @Test
    void excludesAgentsThatAreNotAvailable() {
        AgentCandidate offline = candidate(AgentStatus.OFFLINE, 0, 3, EARLY, SKILL);
        AgentCandidate busy = candidate(AgentStatus.BUSY, 0, 3, EARLY, SKILL);

        assertThat(strategy.rank(List.of(offline, busy), SKILL)).isEmpty();
    }

    @Test
    void excludesAgentsAtCapacity() {
        AgentCandidate full = candidate(AgentStatus.AVAILABLE, 2, 2, EARLY, SKILL);
        AgentCandidate free = candidate(AgentStatus.AVAILABLE, 1, 2, EARLY, SKILL);

        assertThat(strategy.rank(List.of(full, free), SKILL))
                .extracting(AgentCandidate::id)
                .containsExactly(free.id());
    }

    @Test
    void ranksTheAgentWithFewestActiveChatsFirst() {
        AgentCandidate oneChat = candidate(AgentStatus.AVAILABLE, 1, 5, EARLY, SKILL);
        AgentCandidate twoChats = candidate(AgentStatus.AVAILABLE, 2, 5, EARLY, SKILL);
        AgentCandidate noChats = candidate(AgentStatus.AVAILABLE, 0, 5, LATE, SKILL);

        assertThat(strategy.rank(List.of(oneChat, twoChats, noChats), SKILL))
                .extracting(AgentCandidate::id)
                .containsExactly(noChats.id(), oneChat.id(), twoChats.id());
    }

    @Test
    void breaksTiesByCreationTimeThenId() {
        AgentCandidate younger = candidate(AgentStatus.AVAILABLE, 0, 3, LATE, SKILL);
        AgentCandidate older = candidate(AgentStatus.AVAILABLE, 0, 3, EARLY, SKILL);

        assertThat(strategy.rank(List.of(younger, older), SKILL))
                .extracting(AgentCandidate::id)
                .containsExactly(older.id(), younger.id());
    }

    @Test
    void rankingIsTotalEvenWhenLoadAndAgeAreIdentical() {
        AgentCandidate smallId = new AgentCandidate(
                new UUID(0, 1), AgentStatus.AVAILABLE, Set.of(SKILL), 0, 3, EARLY);
        AgentCandidate largeId = new AgentCandidate(
                new UUID(0, 2), AgentStatus.AVAILABLE, Set.of(SKILL), 0, 3, EARLY);

        assertThat(strategy.rank(List.of(largeId, smallId), SKILL))
                .extracting(AgentCandidate::id)
                .containsExactly(smallId.id(), largeId.id());
    }

    private static AgentCandidate candidate(
            AgentStatus status, int activeChats, int capacity, Instant createdAt, UUID... skills) {
        return new AgentCandidate(
                UUID.randomUUID(), status, Set.of(skills), activeChats, capacity, createdAt);
    }
}
