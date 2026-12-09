package com.anike.contactcenter.chat.websocket;

import com.anike.contactcenter.auth.security.JwtAuthorityConverter;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/**
 * Authenticates the STOMP session once, on CONNECT, and stores the resulting
 * authentication on the session. Every later frame (SEND, SUBSCRIBE, DISCONNECT) inherits
 * it, so individual handlers never take an identity from the payload.
 *
 * <p>The token travels in the {@code Authorization: Bearer} native STOMP header rather
 * than a query string, because query strings end up in access logs. A CONNECT without a
 * valid token is rejected with an ERROR frame and no session exists afterwards.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtDecoder jwtDecoder;
    private final JwtAuthorityConverter authorityConverter;

    public StompAuthInterceptor(JwtDecoder jwtDecoder, JwtAuthorityConverter authorityConverter) {
        this.jwtDecoder = jwtDecoder;
        this.authorityConverter = authorityConverter;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            authenticate(accessor);
        } else if (!StompCommand.DISCONNECT.equals(accessor.getCommand())
                && accessor.getUser() == null) {
            // A frame on a channel that never carried a CONNECT (or whose CONNECT was
            // stripped) must not be processed with anonymous identity. DISCONNECT is the
            // exception: when a socket closes without one, Spring synthesizes the frame
            // after the session's user is gone, and rejecting it only turns a normal
            // close into a logged ERROR plus a redundant close of an already-closed
            // socket.
            throw new MessagingException("Not authenticated");
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            throw new MessagingException("Missing access token");
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(header.substring(BEARER_PREFIX.length()));
        } catch (JwtException exception) {
            throw new MessagingException("Invalid access token", exception);
        }
        accessor.setUser(authorityConverter.convert(jwt));
    }
}
