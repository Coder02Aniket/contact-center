package com.anike.contactcenter.presence;

import static org.assertj.core.api.Assertions.assertThat;

import com.anike.contactcenter.AbstractStompIntegrationTest;
import com.anike.contactcenter.chat.api.ChatStatusNotification;
import com.anike.contactcenter.common.websocket.StompError;
import com.anike.contactcenter.routing.api.CreateChatRequest;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import com.anike.contactcenter.routing.service.AssignmentDispatcher;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.stomp.StompSession;

class PresenceIntegrationTest extends AbstractStompIntegrationTest {

    @Autowired
    private ChatSessionRepository chatSessionRepository;

    @Autowired
    private AgentRepository agentRepository;

    @Autowired
    private AssignmentDispatcher assignmentDispatcher;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private PresenceService presenceService;

    @BeforeEach
    void reset() {
        resetState();
    }

    @Test
    void disconnectRequeuesAssignedAndActiveChatsAndFreesCapacity() throws Exception {
        String skill = "Presence-" + UUID.randomUUID();
        AgentAccount agent = newAvailableAgent(skill, 2);
        TestAccount customer = newCustomer();

        UUID activeChat = chatService.create(customer.userId(), new CreateChatRequest(skill, 1)).id();
        chatService.accept(agent.userId(), activeChat);
        UUID assignedChat = chatService.create(customer.userId(), new CreateChatRequest(skill, 1)).id();
        assertThat(activeChats(agent.agentId())).isEqualTo(2);

        StompSession customerSession = connect(customer.token());
        BlockingQueue<ChatStatusNotification> states =
                subscribeQueue(customerSession, topic(activeChat), ChatStatusNotification.class);
        awaitSubscription(customer.userId(), topic(activeChat)::equals);

        StompSession agentSession = connect(agent.token());
        awaitSessionCount(agent.userId(), 1);

        agentSession.disconnect();

        waitUntil(() -> {
            assertThat(chatStatus(activeChat)).isEqualTo(ChatStatus.WAITING);
            assertThat(chatStatus(assignedChat)).isEqualTo(ChatStatus.WAITING);
            assertThat(activeChats(agent.agentId())).isZero();
            assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.OFFLINE);
        });

        ChatStatusNotification notification = states.poll(10, TimeUnit.SECONDS);
        assertThat(notification).as("requeue notification on the chat topic").isNotNull();
        assertThat(notification.status()).isEqualTo(ChatStatus.WAITING);
        assertThat(notification.reason()).isEqualTo("AGENT_OFFLINE");
    }

    @Test
    void connectingMakesAnOfflineAgentAvailable() {
        String skill = "Connect-" + UUID.randomUUID();
        AgentAccount agent = newOfflineAgent(skill, 1);
        assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.OFFLINE);

        connect(agent.token());

        waitUntil(() -> assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.AVAILABLE));
    }

    @Test
    void busyAgentReceivesNothingUntilTheySetThemselvesAvailable() {
        String skill = "Busy-" + UUID.randomUUID();
        AgentAccount agent = newAvailableAgent(skill, 1);
        TestAccount customer = newCustomer();
        StompSession agentSession = connect(agent.token());
        awaitSessionCount(agent.userId(), 1);

        agentSession.send("/app/presence", new PresenceStatusRequest(AgentStatus.BUSY));
        waitUntil(() -> assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.BUSY));

        UUID chatId = chatService.create(customer.userId(), new CreateChatRequest(skill, 1)).id();
        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.WAITING);
        assertThat(activeChats(agent.agentId())).isZero();

        agentSession.send("/app/presence", new PresenceStatusRequest(AgentStatus.AVAILABLE));
        waitUntil(() -> assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.AVAILABLE));
        assignmentDispatcher.drainWaiting();

        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.ASSIGNED);
        assertThat(activeChats(agent.agentId())).isEqualTo(1);
    }

    @Test
    void closingOneOfTwoTabsKeepsTheAgentOnline() {
        String skill = "Tabs-" + UUID.randomUUID();
        AgentAccount agent = newAvailableAgent(skill, 1);
        StompSession first = connect(agent.token());
        StompSession second = connect(agent.token());
        awaitSessionCount(agent.userId(), 2);

        first.disconnect();
        awaitSessionCount(agent.userId(), 1);
        assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.AVAILABLE);

        second.disconnect();
        awaitSessionCount(agent.userId(), 0);
        waitUntil(() -> assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.OFFLINE));
    }

    @Test
    void startupReconciliationDropsStaleSessionSets() {
        AgentAccount agent = newAvailableAgent("Restart-" + UUID.randomUUID(), 1);
        String key = "presence:user:" + agent.userId();
        redis.opsForSet().add(key, "session-from-the-previous-process");
        assertThat(redis.hasKey(key)).isTrue();

        presenceService.reconcileAfterRestart();

        assertThat(redis.hasKey(key)).isFalse();
        assertThat(agentStatus(agent.agentId())).isEqualTo(AgentStatus.OFFLINE);
    }

    @Test
    void customersCannotSetPresence() throws Exception {        TestAccount customer = newCustomer();
        StompSession customerSession = connect(customer.token());
        BlockingQueue<StompError> errors =
                subscribeQueue(customerSession, "/user/queue/errors", StompError.class);
        awaitSubscription(customer.userId(), destination -> destination.contains("/queue/errors"));

        customerSession.send("/app/presence", new PresenceStatusRequest(AgentStatus.AVAILABLE));

        assertThat(nextError(errors).code()).isEqualTo("FORBIDDEN");
        assertThat(redis.hasKey("presence:user:" + customer.userId())).isFalse();
    }

    private void awaitSessionCount(UUID userId, long expected) {
        waitUntil(() -> assertThat(redis.opsForSet().size("presence:user:" + userId)).isEqualTo(expected));
    }

    private AgentStatus agentStatus(UUID agentId) {
        return agentRepository.findById(agentId)
                .orElseThrow(() -> new AssertionError("Agent not found: " + agentId))
                .getStatus();
    }

    private int activeChats(UUID agentId) {
        return agentRepository.findById(agentId)
                .orElseThrow(() -> new AssertionError("Agent not found: " + agentId))
                .getActiveChats();
    }

    private ChatStatus chatStatus(UUID chatId) {
        return chatSessionRepository.findById(chatId)
                .orElseThrow(() -> new AssertionError("Chat not found: " + chatId))
                .getStatus();
    }

    private static String topic(UUID chatId) {
        return "/topic/chat/" + chatId;
    }
}
