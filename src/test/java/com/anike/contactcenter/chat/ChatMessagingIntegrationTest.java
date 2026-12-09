package com.anike.contactcenter.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anike.contactcenter.AbstractStompIntegrationTest;
import com.anike.contactcenter.chat.api.AssignmentNotification;
import com.anike.contactcenter.chat.api.MessageResponse;
import com.anike.contactcenter.chat.api.SendMessageRequest;
import com.anike.contactcenter.common.websocket.StompError;import com.anike.contactcenter.routing.api.CreateChatRequest;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.stomp.StompSession;

class ChatMessagingIntegrationTest extends AbstractStompIntegrationTest {

    @BeforeEach
    void reset() {
        resetState();
    }

    @Test
    void assignmentIsPushedAndCustomerAndAgentExchangeMessages() {
        String skill = "Billing-" + UUID.randomUUID();
        AgentAccount agent = newAvailableAgent(skill, 2);
        TestAccount customer = newCustomer();

        StompSession agentSession = connect(agent.token());
        CompletableFuture<AssignmentNotification> assignment =
                subscribe(agentSession, "/user/queue/assignments", AssignmentNotification.class);
        awaitSubscription(agent.userId(), destination -> destination.contains("/queue/assignments"));

        StompSession customerSession = connect(customer.token());

        UUID chatId = chatService.create(customer.userId(), new CreateChatRequest(skill, 1)).id();
        assertThat(await(assignment).chatId()).isEqualTo(chatId);

        BlockingQueue<MessageResponse> agentInbox =
                subscribeQueue(agentSession, topic(chatId), MessageResponse.class);
        BlockingQueue<MessageResponse> customerInbox =
                subscribeQueue(customerSession, topic(chatId), MessageResponse.class);
        awaitSubscription(agent.userId(), topic(chatId)::equals);
        awaitSubscription(customer.userId(), topic(chatId)::equals);

        chatService.accept(agent.userId(), chatId);

        customerSession.send("/app/chat.send", new SendMessageRequest(chatId, "  My invoice is wrong  "));
        MessageResponse toAgent = firstMessage(agentInbox);
        assertThat(toAgent.body()).isEqualTo("My invoice is wrong");
        assertThat(toAgent.senderId()).isEqualTo(customer.userId());
        assertThat(firstMessage(customerInbox).id()).isEqualTo(toAgent.id());

        agentSession.send("/app/chat.send", new SendMessageRequest(chatId, "Looking into it now"));
        MessageResponse toCustomer = firstMessage(customerInbox);
        assertThat(toCustomer.body()).isEqualTo("Looking into it now");
        assertThat(toCustomer.senderId()).isEqualTo(agent.userId());

        assertThat(messageStore.history(chatId)).hasSize(2);
        assertThat(historyAs(customer, chatId).getBody()).hasSize(2);
    }

    @Test
    void nonParticipantCanNeitherSubscribeNorSend() throws Exception {
        String skill = "Private-" + UUID.randomUUID();
        AgentAccount agent = newAvailableAgent(skill, 1);
        TestAccount customer = newCustomer();
        UUID chatId = createActiveChat(customer, agent, skill);

        TestAccount intruder = newCustomer();
        StompSession intruderSession = connect(intruder.token());
        BlockingQueue<StompError> errors =
                subscribeQueue(intruderSession, "/user/queue/errors", StompError.class);
        awaitSubscription(intruder.userId(), destination -> destination.contains("/queue/errors"));

        BlockingQueue<MessageResponse> leaked =
                subscribeQueue(intruderSession, topic(chatId), MessageResponse.class);

        assertThat(nextError(errors).code()).isEqualTo("FORBIDDEN");

        intruderSession.send("/app/chat.send", new SendMessageRequest(chatId, "let me in"));
        assertThat(nextError(errors).code()).isEqualTo("FORBIDDEN");

        ResponseEntity<String> forbidden = restTemplate.exchange(
                "/api/chats/{id}/messages",
                HttpMethod.GET,
                bearer(intruder),
                String.class,
                chatId);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(messageStore.history(chatId)).isEmpty();
        assertThat(leaked.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void supervisorMayReadATranscriptButNotSpeakInIt() throws Exception {
        String skill = "Observe-" + UUID.randomUUID();
        AgentAccount agent = newAvailableAgent(skill, 1);
        TestAccount customer = newCustomer();
        UUID chatId = createActiveChat(customer, agent, skill);

        TestAccount supervisor = newSupervisor();
        StompSession supervisorSession = connect(supervisor.token());
        BlockingQueue<StompError> errors =
                subscribeQueue(supervisorSession, "/user/queue/errors", StompError.class);
        BlockingQueue<MessageResponse> observed =
                subscribeQueue(supervisorSession, topic(chatId), MessageResponse.class);
        awaitSubscription(supervisor.userId(), destination -> destination.contains("/queue/errors"));
        awaitSubscription(supervisor.userId(), topic(chatId)::equals);

        StompSession customerSession = connect(customer.token());
        customerSession.send("/app/chat.send", new SendMessageRequest(chatId, "Please help"));

        assertThat(firstMessage(observed).body()).isEqualTo("Please help");

        supervisorSession.send("/app/chat.send", new SendMessageRequest(chatId, "I am the supervisor"));
        assertThat(nextError(errors).code()).isEqualTo("FORBIDDEN");
        assertThat(messageStore.history(chatId)).hasSize(1);

        assertThat(historyAs(supervisor, chatId).getBody()).hasSize(1);
    }

    @Test
    void aConnectWithoutAValidTokenIsRejected() {
        CompletableFuture<StompSession> anonymous = connectAsync(null);
        assertThatThrownBy(() -> anonymous.get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class);

        CompletableFuture<StompSession> forged = connectAsync("not-a-real-token");
        assertThatThrownBy(() -> forged.get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class);
    }

    private UUID createActiveChat(TestAccount customer, AgentAccount agent, String skill) {
        UUID chatId = chatService.create(customer.userId(), new CreateChatRequest(skill, 1)).id();
        chatService.accept(agent.userId(), chatId);
        return chatId;
    }

    private ResponseEntity<MessageResponse[]> historyAs(TestAccount account, UUID chatId) {
        ResponseEntity<MessageResponse[]> response = restTemplate.exchange(
                "/api/chats/{id}/messages",
                HttpMethod.GET,
                bearer(account),
                MessageResponse[].class,
                chatId);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response;
    }

    private static HttpEntity<Void> bearer(TestAccount account) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(account.token());
        return new HttpEntity<>(headers);
    }

    private static String topic(UUID chatId) {
        return "/topic/chat/" + chatId;
    }
}
