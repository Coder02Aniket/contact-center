package com.anike.contactcenter.routing.repository;

import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatSessionRepository extends JpaRepository<ChatSession, UUID> {

    /**
     * Claims exactly one waiting chat. SKIP LOCKED is the whole point: a second assigner
     * does not block on the row this transaction is about to assign, it takes the next
     * chat instead. Ordering is priority (1 = most urgent) then age, so the most urgent
     * and longest-waiting request wins.
     *
     * Must run inside a transaction; the row lock is held until commit.
     */
    @Query(value = """
            SELECT * FROM chat_sessions
            WHERE status = 'WAITING'
            ORDER BY priority ASC, created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<ChatSession> claimNextWaiting();

    /**
     * Same claim, minus chats this assigner already found unstaffable. Without this, a
     * chat requiring a skill nobody has would sit at the head of the global queue and
     * block every chat behind it.
     */
    @Query(value = """
            SELECT * FROM chat_sessions
            WHERE status = 'WAITING'
              AND id NOT IN (:excluded)
            ORDER BY priority ASC, created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<ChatSession> claimNextWaitingExcluding(@Param("excluded") Collection<UUID> excluded);

    /**
     * Locks every unaccepted assignment older than the cutoff. SKIP LOCKED lets a chat
     * that is being accepted or closed right now be skipped rather than blocked on.
     */
    @Query(value = """
            SELECT * FROM chat_sessions
            WHERE status = 'ASSIGNED'
              AND assigned_at < :cutoff
            ORDER BY assigned_at ASC
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<ChatSession> claimExpiredAssignments(@Param("cutoff") Instant cutoff);

    /**
     * Locks a single chat so accepted and close transitions serialize. Without the lock,
     * two concurrent closes of the same chat would both release a capacity slot and
     * decrement the agent's counter twice for one assignment.
     */
    @Query(value = "SELECT * FROM chat_sessions WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<ChatSession> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Locks every chat an agent still holds so an offline transition can requeue them
     * one at a time. ORDER BY id gives concurrent lifecycle calls the same lock order.
     * A second caller in READ COMMITTED re-evaluates the predicate after the wait, so a
     * chat already requeued is not returned twice.
     */
    @Query(value = """
            SELECT * FROM chat_sessions
            WHERE assigned_agent_id = :agentId
              AND status IN ('ASSIGNED', 'ACTIVE')
            ORDER BY id
            FOR UPDATE
            """, nativeQuery = true)
    List<ChatSession> claimInProgressForAgent(@Param("agentId") UUID agentId);

    @Query(value = """
            SELECT * FROM chat_sessions
            WHERE status IN ('ASSIGNED', 'ACTIVE')
            ORDER BY id
            FOR UPDATE
            """, nativeQuery = true)
    List<ChatSession> claimAllInProgress();

    @EntityGraph(attributePaths = "requiredSkill")
    List<ChatSession> findByStatusOrderByPriorityAscCreatedAtAsc(ChatStatus status);

    /**
     * The agent console's initial paint. Without it, a reload would silently drop an
     * assignment the agent had not accepted yet.
     */
    @EntityGraph(attributePaths = "requiredSkill")
    List<ChatSession> findByAssignedAgentIdAndStatusInOrderByCreatedAtAsc(
            UUID assignedAgentId, Collection<ChatStatus> statuses);
}
