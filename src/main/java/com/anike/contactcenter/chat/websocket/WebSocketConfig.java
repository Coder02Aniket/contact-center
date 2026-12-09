package com.anike.contactcenter.chat.websocket;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * STOMP over native WebSocket at {@code /ws}.
 *
 * <p>The HTTP handshake is deliberately not the authentication point: browsers cannot
 * set an Authorization header on a WebSocket dial the way they can on fetch. The token is
 * therefore presented in the CONNECT frame and checked by
 * {@link StompAuthInterceptor} before any subscription or send is accepted. The handshake
 * itself is permitted in {@code SecurityConfig} for that reason.
 *
 * <p>Heartbeats are what make a half-open connection disposable: the broker expects a
 * client beat within twice the negotiated interval and closes the session when it stops
 * arriving, which is what ultimately fires a disconnect for an agent whose laptop slept.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer, DisposableBean {

    private static final long[] HEARTBEAT_MILLIS = {10_000, 10_000};

    private final StompAuthInterceptor authInterceptor;
    private final StompSubscriptionAuthorizer subscriptionAuthorizer;
    private final String[] allowedOriginPatterns;
    private final ThreadPoolTaskScheduler heartbeatScheduler;

    public WebSocketConfig(
            StompAuthInterceptor authInterceptor,
            StompSubscriptionAuthorizer subscriptionAuthorizer,
            @Value("${app.websocket.allowed-origin-patterns:http://localhost:5173}") String[] allowedOriginPatterns) {
        this.authInterceptor = authInterceptor;
        this.subscriptionAuthorizer = subscriptionAuthorizer;
        this.allowedOriginPatterns = allowedOriginPatterns;
        // Not a bean on purpose: a TaskScheduler bean would also be picked up by
        // @Scheduled, and heartbeats must not compete with sweeps for a thread.
        this.heartbeatScheduler = new ThreadPoolTaskScheduler();
        this.heartbeatScheduler.setPoolSize(1);
        this.heartbeatScheduler.setThreadNamePrefix("stomp-heartbeat-");
        this.heartbeatScheduler.initialize();
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOriginPatterns);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // User destinations are resolved to /queue/{name}-user{session}, so the broker
        // needs /queue; /user is the client-side prefix, configured below, not a broker
        // prefix.
        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(HEARTBEAT_MILLIS)
                .setTaskScheduler(heartbeatScheduler);
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // Order matters: authenticate CONNECT, then authorize SUBSCRIBE with that user.
        registration.interceptors(authInterceptor, subscriptionAuthorizer);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration
                .setMessageSizeLimit(64 * 1024)
                .setSendBufferSizeLimit(512 * 1024)
                .setSendTimeLimit(15_000);
    }

    @Override
    public void destroy() {
        heartbeatScheduler.shutdown();
    }
}
