package com.anike.contactcenter.presence;

import java.security.Principal;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Bridges STOMP session lifecycle to presence. A disconnect event fires for a clean
 * DISCONNECT frame, for a heartbeat timeout and for a closed socket, so this is also the
 * path that requeues an agent's chats when their network drops mid-conversation.
 */
@Component
public class PresenceSessionListener {

    private static final String AGENT_ROLE = "ROLE_AGENT";

    private final PresenceService presenceService;

    public PresenceSessionListener(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        handle(event.getUser(), event.getMessage(), true);
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        handle(event.getUser(), event.getMessage(), false);
    }

    private void handle(Principal user, Message<byte[]> message, boolean connected) {
        if (!isAgent(user)) {
            return;
        }
        String sessionId = StompHeaderAccessor.wrap(message).getSessionId();
        if (sessionId == null) {
            return;
        }
        UUID userId = UUID.fromString(user.getName());
        if (connected) {
            presenceService.connected(userId, sessionId);
        } else {
            presenceService.disconnected(userId, sessionId);
        }
    }

    private static boolean isAgent(Principal user) {
        if (!(user instanceof Authentication authentication)) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(AGENT_ROLE::equals);
    }
}
