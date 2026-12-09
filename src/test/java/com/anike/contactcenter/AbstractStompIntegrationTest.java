package com.anike.contactcenter;

import static org.assertj.core.api.Assertions.assertThat;

import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.security.JwtTokenService;
import com.anike.contactcenter.auth.service.AccountProvisioningService;
import com.anike.contactcenter.chat.api.MessageResponse;
import com.anike.contactcenter.chat.service.MessageStore;
import com.anike.contactcenter.common.websocket.StompError;
import com.anike.contactcenter.routing.api.AgentResponse;
import com.anike.contactcenter.routing.api.ProvisionAgentRequest;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.service.AgentProvisioningService;
import com.anike.contactcenter.routing.service.ChatService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.WebSocketContainer;
import java.lang.reflect.Type;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpSubscription;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Base for tests that need a real HTTP listener, because a STOMP handshake cannot be
 * served by MockMvc. Uses the same disposable containers as the MockMvc suite.
 *
 * <p>Subscriptions are awaited through {@link SimpUserRegistry} before a test sends
 * anything: a STOMP protocol has no delivery guarantee for a frame that races the
 * SUBSCRIBE it depends on.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class AbstractStompIntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final int INBOUND_BUFFER_BYTES = 512 * 1024;

    @LocalServerPort
    protected int port;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected TestRestTemplate restTemplate;

    @Autowired
    protected AccountProvisioningService accountProvisioningService;

    @Autowired
    protected AgentProvisioningService agentProvisioningService;

    @Autowired
    protected AgentRepository agentRepository;

    @Autowired
    protected ChatService chatService;

    @Autowired
    protected MessageStore messageStore;

    @Autowired
    protected JwtTokenService jwtTokenService;

    @Autowired
    protected SimpUserRegistry userRegistry;

    private final List<WebSocketStompClient> clients = new ArrayList<>();
    private final List<StompSession> sessions = new ArrayList<>();

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        TestInfrastructure.register(registry);
    }

    @AfterEach
    void closeConnections() {
        for (StompSession session : sessions) {
            try {
                session.disconnect();
            } catch (RuntimeException ignored) {
                // A test that asserted on a rejected connect never got a session.
            }
        }
        sessions.clear();
        clients.forEach(WebSocketStompClient::stop);
        clients.clear();
    }

    protected StompSession connect(String token) {
        try {
            return connectAsync(token).get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while connecting", exception);
        } catch (ExecutionException | java.util.concurrent.TimeoutException exception) {
            throw new IllegalStateException("STOMP connection failed", exception);
        }
    }

    protected CompletableFuture<StompSession> connectAsync(String token) {
        // The container's default inbound text ceiling is 8 KB. A supervisor overview
        // carrying the full agent roster is larger than that, and an over-sized frame
        // closes the socket instead of failing the assertion that actually cares.
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        container.setDefaultMaxTextMessageBufferSize(INBOUND_BUFFER_BYTES);
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient(container));
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        client.setMessageConverter(converter);
        clients.add(client);

        StompHeaders connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        CompletableFuture<StompSession> connected = client.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                connectHeaders,
                new StompSessionHandlerAdapter() {
                });
        connected.thenAccept(sessions::add);
        return connected;
    }

    protected <T> CompletableFuture<T> subscribe(StompSession session, String destination, Class<T> payloadType) {
        CompletableFuture<T> next = new CompletableFuture<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return payloadType;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                next.complete(payloadType.cast(payload));
            }
        });
        return next;
    }

    protected <T> BlockingQueue<T> subscribeQueue(StompSession session, String destination, Class<T> payloadType) {
        BlockingQueue<T> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return payloadType;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add(payloadType.cast(payload));
            }
        });
        return queue;
    }

    protected void awaitSubscription(UUID userId, Predicate<String> destination) {
        waitUntil(() -> {
            SimpUser user = userRegistry.getUser(userId.toString());
            assertThat(user).as("user %s has an active STOMP session", userId).isNotNull();
            boolean matched = user.getSessions().stream()
                    .flatMap(session -> session.getSubscriptions().stream())
                    .map(SimpSubscription::getDestination)
                    .anyMatch(destination);
            assertThat(matched).as("subscription matching the expected destination").isTrue();
        });
    }

    protected HttpEntity<Void> bearer(TestAccount account) {
        return bearer(account.token());
    }

    protected HttpEntity<Void> bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }

    protected static <T> T await(CompletableFuture<T> future) {
        try {
            return future.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while awaiting a STOMP frame", exception);
        } catch (ExecutionException | java.util.concurrent.TimeoutException exception) {
            throw new AssertionError("STOMP frame did not arrive", exception);
        }
    }

    protected static void waitUntil(Runnable assertion) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        AssertionError last = null;
        while (System.nanoTime() < deadline) {
            try {
                assertion.run();
                return;
            } catch (AssertionError failure) {
                last = failure;
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Interrupted while waiting", exception);
            }
        }
        throw last == null ? new AssertionError("Condition was not met in time") : last;
    }

    protected void resetState() {
        jdbcTemplate.update("delete from chat_sessions");
        jdbcTemplate.update("update agents set active_chats = 0");
    }

    /**
     * Provisioned but never brought online; used to prove that a CONNECT is what makes an
     * agent routable.
     */
    protected AgentAccount newOfflineAgent(String skill, int capacity) {
        String email = uniqueEmail("agent");
        AgentResponse agent = agentProvisioningService.provision(
                new ProvisionAgentRequest(email, PASSWORD, "Agent", capacity, List.of(skill)));
        return new AgentAccount(agent.id(), agent.userId(), email, token(agent.userId(), email, Role.AGENT));
    }

    protected TestAccount newCustomer() {
        String email = uniqueEmail("customer");
        AccountProvisioningService.ProvisionedAccount account =
                accountProvisioningService.createUser(email, PASSWORD, Role.CUSTOMER, "Customer");
        return new TestAccount(account.id(), email, token(account.id(), email, Role.CUSTOMER));
    }

    protected AgentAccount newAvailableAgent(String skill, int capacity) {
        String email = uniqueEmail("agent");
        AgentResponse agent = agentProvisioningService.provision(
                new ProvisionAgentRequest(email, PASSWORD, "Agent", capacity, List.of(skill)));
        agentRepository.updateStatus(agent.id(), AgentStatus.AVAILABLE);
        return new AgentAccount(agent.id(), agent.userId(), email, token(agent.userId(), email, Role.AGENT));
    }


    protected TestAccount newSupervisor() {
        String email = uniqueEmail("supervisor");
        AccountProvisioningService.ProvisionedAccount account =
                accountProvisioningService.createUser(email, PASSWORD, Role.SUPERVISOR, "Supervisor");
        return new TestAccount(account.id(), email, token(account.id(), email, Role.SUPERVISOR));
    }

    protected String token(UUID userId, String email, Role role) {
        return jwtTokenService.issue(userId, email, role).value();
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    protected record TestAccount(UUID userId, String email, String token) {
    }

    protected record AgentAccount(UUID agentId, UUID userId, String email, String token) {
    }

    protected MessageResponse firstMessage(BlockingQueue<MessageResponse> queue) {
        try {
            MessageResponse message = queue.poll(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            assertThat(message).as("message delivered to subscriber").isNotNull();
            return message;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for a message", exception);
        }
    }

    protected static StompError nextError(BlockingQueue<StompError> errors) throws InterruptedException {
        StompError error = errors.poll(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        assertThat(error).as("STOMP error delivered to /user/queue/errors").isNotNull();
        return error;
    }
}
