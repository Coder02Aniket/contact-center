package com.anike.contactcenter.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import com.anike.contactcenter.AbstractStompIntegrationTest;
import com.anike.contactcenter.common.websocket.StompError;
import com.anike.contactcenter.routing.api.CreateChatRequest;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.repository.SkillRepository;
import com.anike.contactcenter.supervisor.api.AgentView;
import com.anike.contactcenter.supervisor.api.SupervisorOverview;
import com.anike.contactcenter.supervisor.api.WaitingChatView;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class SupervisorOverviewIntegrationTest extends AbstractStompIntegrationTest {

    private static final String FEED = "/topic/supervisor/overview";

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void reset() {
        resetState();
    }

    @Test
    void snapshotReportsTheWaitingChatAndTheAgentRoster() {
        String queueSkill = "Queue-" + UUID.randomUUID();
        String rosterSkill = "Roster-" + UUID.randomUUID();
        defineSkill(queueSkill);

        TestAccount customer = newCustomer();
        UUID chatId = chatService.create(customer.userId(), new CreateChatRequest(queueSkill, 2)).id();
        AgentAccount agent = newOfflineAgent(rosterSkill, 3);

        SupervisorOverview overview = overviewAs(newSupervisor());

        assertThat(overview.queueDepth()).isEqualTo(overview.waiting().size());
        assertThat(overview.oldestWaitSeconds()).isGreaterThanOrEqualTo(0);

        WaitingChatView waiting = overview.waiting().stream()
                .filter(view -> view.chatId().equals(chatId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Waiting chat missing from the snapshot"));
        assertThat(waiting.requiredSkill()).isEqualTo(queueSkill);
        assertThat(waiting.priority()).isEqualTo(2);
        assertThat(waiting.waitSeconds()).isGreaterThanOrEqualTo(0);

        AgentView view = overview.agents().stream()
                .filter(candidate -> candidate.agentId().equals(agent.agentId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Agent missing from the snapshot"));
        assertThat(view.status()).isEqualTo(AgentStatus.OFFLINE);
        assertThat(view.capacity()).isEqualTo(3);
        assertThat(view.displayName()).isNotBlank();
        assertThat(view.skills()).containsExactly(rosterSkill);

        assertThat(overview.availableAgents() + overview.busyAgents() + overview.offlineAgents())
                .isEqualTo(overview.agents().size());
    }

    @Test
    void overviewIsRestrictedToSupervisors() {
        TestAccount customer = newCustomer();
        AgentAccount agent = newOfflineAgent("Denied-" + UUID.randomUUID(), 1);

        assertThat(getOverview(customer).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(getOverview(agent).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void feedIsBroadcastToSupervisorsAndRefusedToOthers() throws Exception {
        TestAccount supervisor = newSupervisor();
        StompSession supervisorSession = connect(supervisor.token());
        BlockingQueue<SupervisorOverview> feed =
                subscribeQueue(supervisorSession, FEED, SupervisorOverview.class);
        awaitSubscription(supervisor.userId(), FEED::equals);

        SupervisorOverview pushed = feed.poll(10, TimeUnit.SECONDS);
        assertThat(pushed).as("overview frame on the supervisor feed").isNotNull();
        assertThat(pushed.generatedAt()).isNotNull();
        assertThat(pushed.queueDepth()).isEqualTo(pushed.waiting().size());

        TestAccount customer = newCustomer();
        StompSession customerSession = connect(customer.token());
        BlockingQueue<StompError> errors =
                subscribeQueue(customerSession, "/user/queue/errors", StompError.class);
        awaitSubscription(customer.userId(), destination -> destination.contains("/queue/errors"));

        subscribeQueue(customerSession, FEED, SupervisorOverview.class);

        assertThat(nextError(errors).code()).isEqualTo("FORBIDDEN");
    }

    private SupervisorOverview overviewAs(TestAccount account) {
        ResponseEntity<SupervisorOverview> response = getOverview(account);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }

    private ResponseEntity<SupervisorOverview> getOverview(TestAccount account) {
        return getOverview(account.token());
    }

    private ResponseEntity<SupervisorOverview> getOverview(AgentAccount account) {
        return getOverview(account.token());
    }

    private ResponseEntity<SupervisorOverview> getOverview(String token) {
        return restTemplate.exchange("/api/supervisor/overview", HttpMethod.GET, bearer(token), SupervisorOverview.class);
    }

    private void defineSkill(String name) {
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> skillRepository.insertIfAbsent(UUID.randomUUID(), name));
    }
}
