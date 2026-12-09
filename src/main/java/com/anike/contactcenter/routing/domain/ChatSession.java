package com.anike.contactcenter.routing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/**
 * One customer request for help. The status transitions are the only legal moves; every
 * method checks the current status so a racing caller gets an exception instead of an
 * entity in an impossible state. Callers that need a specific HTTP response translate
 * the exception in the service layer.
 */
@Entity
@Table(name = "chat_sessions")
public class ChatSession {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    /**
     * Plain UUID: the customer is a user owned by the auth module, and routing must not
     * depend on another module's entity.
     */
    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    /**
     * Plain UUID for the same reason. Queues are not routable yet, so this stays null
     * until a queue assignment feature exists; the column is here so chats are never
     * modelled as queue-less later.
     */
    @Column(name = "queue_id", updatable = false)
    private UUID queueId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "required_skill_id", updatable = false)
    private Skill requiredSkill;

    @Column(nullable = false)
    private int priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatStatus status;

    @Column(name = "assigned_agent_id")
    private UUID assignedAgentId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected ChatSession() {
        // Required by JPA.
    }

    public static ChatSession create(UUID customerId, UUID queueId, Skill requiredSkill, int priority) {
        if (priority < 1 || priority > 5) {
            throw new IllegalArgumentException("priority must be between 1 and 5");
        }
        ChatSession chat = new ChatSession();
        chat.id = UUID.randomUUID();
        chat.customerId = Objects.requireNonNull(customerId, "customerId");
        chat.queueId = queueId;
        chat.requiredSkill = requiredSkill;
        chat.priority = priority;
        chat.status = ChatStatus.WAITING;
        return chat;
    }

    public void assignTo(UUID agentId, Instant now) {
        requireStatus(ChatStatus.WAITING, "only a waiting chat can be assigned");
        this.assignedAgentId = Objects.requireNonNull(agentId, "agentId");
        this.assignedAt = Objects.requireNonNull(now, "now");
        this.status = ChatStatus.ASSIGNED;
    }

    public void accept(Instant now) {
        requireStatus(ChatStatus.ASSIGNED, "only an assigned chat can be accepted");
        this.acceptedAt = Objects.requireNonNull(now, "now");
        this.status = ChatStatus.ACTIVE;
    }

    /**
     * Returns an unaccepted assignment to the queue. assignedAt is cleared so the next
     * assignment starts a fresh timeout window and the waiting list shows no stale
     * agent.
     */
    public void requeue() {
        requireStatus(ChatStatus.ASSIGNED, "only an assigned chat can be requeued");
        returnToQueue();
    }

    /**
     * Returns an assigned or already-accepted chat to the queue because its agent is
     * gone. acceptedAt is cleared with the assignment so the next agent gets a full
     * accept window and the transcript has no second-hand acceptance time. Messages are
     * untouched: the next agent must be able to read the conversation so far.
     */
    public void requeueFromAgent() {
        if (!isInProgress()) {
            throw new IllegalStateException(
                    "only an in-progress chat can be returned to the queue (was " + status + ")");
        }
        returnToQueue();
    }

    private void returnToQueue() {
        this.assignedAgentId = null;
        this.assignedAt = null;
        this.acceptedAt = null;
        this.status = ChatStatus.WAITING;
    }

    /**
     * Closing keeps assignedAgentId and acceptedAt: the transcript needs to know who
     * handled the chat, even though the chat is no longer in progress.
     */
    public void close(Instant now) {
        if (status == ChatStatus.CLOSED) {
            throw new IllegalStateException("chat is already closed");
        }
        this.closedAt = Objects.requireNonNull(now, "now");
        this.status = ChatStatus.CLOSED;
    }

    public boolean isInProgress() {
        return status == ChatStatus.ASSIGNED || status == ChatStatus.ACTIVE;
    }

    public UUID requiredSkillId() {
        return requiredSkill == null ? null : requiredSkill.getId();
    }

    private void requireStatus(ChatStatus expected, String message) {
        if (status != expected) {
            throw new IllegalStateException(message + " (was " + status + ")");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getQueueId() {
        return queueId;
    }

    public Skill getRequiredSkill() {
        return requiredSkill;
    }

    public int getPriority() {
        return priority;
    }

    public ChatStatus getStatus() {
        return status;
    }

    public UUID getAssignedAgentId() {
        return assignedAgentId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof ChatSession chat && id.equals(chat.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
