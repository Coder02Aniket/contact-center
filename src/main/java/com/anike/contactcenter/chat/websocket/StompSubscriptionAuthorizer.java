package com.anike.contactcenter.chat.websocket;

import com.anike.contactcenter.chat.service.ChatParticipantPolicy;
import com.anike.contactcenter.common.error.NotFoundException;
import com.anike.contactcenter.common.websocket.StompErrorResponder;
import java.util.UUID;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Authorizes subscriptions, not just sends. A browser that renders no button is not a
 * security boundary; this interceptor is. A denied subscription is dropped and the
 * reason is delivered on the caller's private error queue, which leaves the connection
 * usable instead of tearing it down.
 */
@Component
public class StompSubscriptionAuthorizer implements ChannelInterceptor {

    static final String CHAT_TOPIC_PREFIX = "/topic/chat/";
    static final String SUPERVISOR_TOPIC_PREFIX = "/topic/supervisor/";
    static final String USER_QUEUE_PREFIX = "/user/queue/";

    private final ChatParticipantPolicy participantPolicy;
    private final StompErrorResponder errorResponder;

    public StompSubscriptionAuthorizer(
            ChatParticipantPolicy participantPolicy, StompErrorResponder errorResponder) {
        this.participantPolicy = participantPolicy;
        this.errorResponder = errorResponder;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || !StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            return message;
        }
        if (!(accessor.getUser() instanceof Authentication authentication)) {
            errorResponder.send(accessor.getUser(), "FORBIDDEN", "Not authenticated", accessor.getDestination());
            return null;
        }
        String destination = accessor.getDestination();
        try {
            authorize(destination, authentication);
        } catch (AccessDeniedException | NotFoundException | IllegalArgumentException exception) {
            errorResponder.send(
                    authentication, "FORBIDDEN", "You may not subscribe to " + destination, destination);
            return null;
        }
        return message;
    }

    private void authorize(String destination, Authentication authentication) {
        if (destination == null) {
            throw new AccessDeniedException("A subscription needs a destination");
        }
        if (destination.startsWith(SUPERVISOR_TOPIC_PREFIX)) {
            requireSupervisor(authentication, destination);
            return;
        }
        if (destination.startsWith(CHAT_TOPIC_PREFIX)) {
            UUID chatId = UUID.fromString(destination.substring(CHAT_TOPIC_PREFIX.length()));
            participantPolicy.requireParticipant(chatId, userId(authentication), isSupervisor(authentication));
            return;
        }
        if (destination.startsWith(USER_QUEUE_PREFIX)) {
            // Personal queue: the broker resolves it against the authenticated session,
            // so a caller can only ever reach their own.
            return;
        }
        throw new AccessDeniedException("Unknown subscription destination");
    }

    private static void requireSupervisor(Authentication authentication, String destination) {
        boolean supervisor = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_SUPERVISOR"::equals);
        if (!supervisor) {
            throw new AccessDeniedException("Supervisor feed is restricted");
        }
    }

    static boolean isSupervisor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_SUPERVISOR"::equals);
    }

    static UUID userId(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
