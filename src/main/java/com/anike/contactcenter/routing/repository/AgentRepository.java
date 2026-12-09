package com.anike.contactcenter.routing.repository;

import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.AgentStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface AgentRepository extends JpaRepository<Agent, UUID> {

    Optional<Agent> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    List<Agent> findByStatus(AgentStatus status);

    /**
     * The supervisor roster. Skills are fetched eagerly because the snapshot is built
     * outside the repository call.
     */
    @EntityGraph(attributePaths = "skills")
    @Query("select a from Agent a order by a.id")
    List<Agent> findAllWithSkills();

    /**
     * Candidates for a chat with no required skill. Skills are fetched eagerly because
     * the routing strategy reads them outside the repository call.
     */
    @EntityGraph(attributePaths = "skills")
    @Query("""
            select a from Agent a
            where a.status = :status
              and a.activeChats < a.capacity
            """)
    List<Agent> findEligible(@Param("status") AgentStatus status);

    /**
     * Candidates for a chat that requires a skill. The join is the filter; the
     * entity graph is what lets the strategy see the whole skill set of each candidate.
     */
    @EntityGraph(attributePaths = "skills")
    @Query("""
            select distinct a from Agent a
            join a.skills s
            where a.status = :status
              and a.activeChats < a.capacity
              and s.id = :skillId
            """)
    List<Agent> findEligibleForSkill(@Param("status") AgentStatus status, @Param("skillId") UUID skillId);

    /**
     * A single-row status change. Presence (Phase 3) will drive this too, and doing it as
     * one UPDATE avoids loading an agent whose skills may not be initialized.
     */
    @Transactional
    @Modifying
    @Query("update Agent a set a.status = :status where a.id = :id")
    int updateStatus(@Param("id") UUID id, @Param("status") AgentStatus status);

    /**
     * Conditional status change used when going online: a reconnect must not overwrite
     * an explicit BUSY with AVAILABLE.
     */
    @Transactional
    @Modifying
    @Query("update Agent a set a.status = :target where a.id = :id and a.status = :expected")
    int updateStatusIf(
            @Param("id") UUID id,
            @Param("expected") AgentStatus expected,
            @Param("target") AgentStatus target);

    @Transactional
    @Modifying
    @Query("update Agent a set a.status = :status where a.status <> :status")
    int updateAllStatus(@Param("status") AgentStatus status);

    /**
     * Reserves one slot. A single-row conditional UPDATE: zero rows means the agent is
     * full, gone or not AVAILABLE, and the caller simply tries the next candidate.
     * Because the condition is re-evaluated after any row-lock wait under READ COMMITTED,
     * two assigners cannot both reserve the last slot.
     */
    @Modifying
    @Query(value = """
            update agents
            set active_chats = active_chats + 1
            where id = :agentId
              and status = 'AVAILABLE'
              and active_chats < capacity
            """, nativeQuery = true)
    int tryReserveCapacity(@Param("agentId") UUID agentId);

    /**
     * Gives a slot back. The active_chats > 0 guard means a duplicate release is a no-op
     * instead of a constraint violation, which matters because close and the timeout
     * sweep are independent paths to the same decrement.
     */
    @Modifying
    @Query(value = """
            update agents
            set active_chats = active_chats - 1
            where id = :agentId
              and active_chats > 0
            """, nativeQuery = true)
    int releaseCapacity(@Param("agentId") UUID agentId);
}
