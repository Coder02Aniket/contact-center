package com.anike.contactcenter.chat.api;

import com.anike.contactcenter.chat.service.ChatParticipantPolicy;
import com.anike.contactcenter.chat.service.MessageStore;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Transcript read for reconnects and for the agent console opening a chat. Sending is
 * STOMP-only ({@code /app/chat.send}); this endpoint is the catch-up path.
 */
@RestController
@RequestMapping("/api/chats/{chatId}/messages")
public class ChatMessageController {

    private final ChatParticipantPolicy participantPolicy;
    private final MessageStore messageStore;

    public ChatMessageController(ChatParticipantPolicy participantPolicy, MessageStore messageStore) {
        this.participantPolicy = participantPolicy;
        this.messageStore = messageStore;
    }

    @GetMapping
    public List<MessageResponse> history(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID chatId) {
        participantPolicy.requireParticipant(chatId, callerId(jwt), isSupervisor(jwt));
        return messageStore.history(chatId);
    }

    private static UUID callerId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static boolean isSupervisor(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("SUPERVISOR");
    }
}
