package com.anike.contactcenter.routing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "agents")
public class Agent {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    /**
     * Plain UUID rather than a JPA association: the user entity belongs to the auth
     * module, and routing must not reach into another module's persistence model.
     */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentStatus status;

    @Column(nullable = false)
    private int capacity;

    /**
     * Number of chats currently assigned or active for this agent. Maintained by the
     * conditional UPDATE in AgentRepository, never by loading and saving the entity,
     * because a read-modify-write would lose concurrent increments.
     */
    @Column(name = "active_chats", nullable = false)
    private int activeChats;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "agent_skills",
            joinColumns = @JoinColumn(name = "agent_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> skills = new HashSet<>();

    protected Agent() {
        // Required by JPA.
    }

    private Agent(UUID id, UUID userId, int capacity, Set<Skill> skills) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.status = AgentStatus.OFFLINE;
        this.capacity = capacity;
        this.activeChats = 0;
        this.skills = new HashSet<>(Objects.requireNonNull(skills, "skills"));
    }

    /**
     * A newly provisioned agent starts OFFLINE: they are only routable once presence
     * reports them as AVAILABLE, which is a Phase 3 concern.
     */
    public static Agent provision(UUID userId, int capacity, Collection<Skill> skills) {
        return new Agent(UUID.randomUUID(), userId, capacity, new LinkedHashSet<>(skills));
    }

    public void changeStatus(AgentStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public void changeCapacity(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (capacity < activeChats) {
            throw new IllegalArgumentException("capacity cannot be below the number of active chats");
        }
        this.capacity = capacity;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public AgentStatus getStatus() {
        return status;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getActiveChats() {
        return activeChats;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Set<Skill> getSkills() {
        return Collections.unmodifiableSet(skills);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Agent agent && id.equals(agent.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
