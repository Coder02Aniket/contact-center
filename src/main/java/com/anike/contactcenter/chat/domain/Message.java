package com.anike.contactcenter.chat.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One message in a chat transcript. Chat and sender are plain UUIDs: the chat session
 * belongs to routing and the account belongs to auth, and the chat module deliberately
 * holds neither entity. The database still enforces both foreign keys.
 */
@Entity
@Table(name = "messages")
public class Message {

    public static final int MAX_BODY_LENGTH = 4000;

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "chat_id", nullable = false, updatable = false)
    private UUID chatId;

    @Column(name = "sender_id", nullable = false, updatable = false)
    private UUID senderId;

    @Column(nullable = false, length = MAX_BODY_LENGTH)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Message() {
        // Required by JPA.
    }

    public static Message create(UUID chatId, UUID senderId, String body, Instant createdAt) {
        String normalized = body == null ? "" : body.strip();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("message body must not be blank");
        }
        if (normalized.length() > MAX_BODY_LENGTH) {
            throw new IllegalArgumentException(
                    "message body must not exceed " + MAX_BODY_LENGTH + " characters");
        }
        Message message = new Message();
        message.id = UUID.randomUUID();
        message.chatId = Objects.requireNonNull(chatId, "chatId");
        message.senderId = Objects.requireNonNull(senderId, "senderId");
        message.body = normalized;
        message.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        return message;
    }

    public UUID getId() {
        return id;
    }

    public UUID getChatId() {
        return chatId;
    }

    public UUID getSenderId() {
        return senderId;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Message message && id.equals(message.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
