package com.anike.contactcenter.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anike.contactcenter.chat.domain.Message;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MessageTest {

    private static final UUID CHAT = UUID.randomUUID();
    private static final UUID SENDER = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void stripsSurroundingWhitespaceAndKeepsTheRest() {
        Message message = Message.create(CHAT, SENDER, "  hello\nworld  ", NOW);

        assertThat(message.getBody()).isEqualTo("hello\nworld");
        assertThat(message.getChatId()).isEqualTo(CHAT);
        assertThat(message.getSenderId()).isEqualTo(SENDER);
        assertThat(message.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsBlankBodies() {
        assertThatThrownBy(() -> Message.create(CHAT, SENDER, "   \n ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> Message.create(CHAT, SENDER, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void rejectsBodiesOverTheLimitButAcceptsExactlyTheLimit() {
        String atLimit = "x".repeat(Message.MAX_BODY_LENGTH);
        assertThat(Message.create(CHAT, SENDER, atLimit, NOW).getBody()).hasSize(Message.MAX_BODY_LENGTH);

        String overLimit = "x".repeat(Message.MAX_BODY_LENGTH + 1);
        assertThatThrownBy(() -> Message.create(CHAT, SENDER, overLimit, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(Message.MAX_BODY_LENGTH));
    }

    @Test
    void requiresChatSenderAndTimestamp() {
        assertThatThrownBy(() -> Message.create(null, SENDER, "hi", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Message.create(CHAT, null, "hi", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Message.create(CHAT, SENDER, "hi", null))
                .isInstanceOf(NullPointerException.class);
    }
}
