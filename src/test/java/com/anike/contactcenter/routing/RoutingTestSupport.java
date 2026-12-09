package com.anike.contactcenter.routing;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anike.contactcenter.AbstractIntegrationTest;
import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.service.AccountProvisioningService;
import com.anike.contactcenter.routing.api.AgentResponse;
import com.anike.contactcenter.routing.api.CreateChatRequest;
import com.anike.contactcenter.routing.api.ProvisionAgentRequest;
import com.anike.contactcenter.routing.domain.Agent;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.domain.ChatSession;
import com.anike.contactcenter.routing.domain.ChatStatus;
import com.anike.contactcenter.routing.repository.AgentRepository;
import com.anike.contactcenter.routing.repository.ChatSessionRepository;
import com.anike.contactcenter.routing.repository.SkillRepository;
import com.anike.contactcenter.routing.service.AgentProvisioningService;
import com.anike.contactcenter.routing.service.AssignmentService;
import com.anike.contactcenter.routing.service.AssignmentTimeoutRequeuer;
import com.anike.contactcenter.routing.service.ChatDataService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Shared fixtures for the routing integration tests. Every test starts from an empty
 * chat table and zeroed agent counters so a waiting-list assertion sees only the chats it
 * created, not whatever a previous test left behind.
 */
abstract class RoutingTestSupport extends AbstractIntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected AccountProvisioningService accountProvisioningService;

    @Autowired
    protected AgentProvisioningService agentProvisioningService;

    @Autowired
    protected AgentRepository agentRepository;

    @Autowired
    protected ChatSessionRepository chatSessionRepository;

    @Autowired
    protected AssignmentService assignmentService;

    @Autowired
    protected AssignmentTimeoutRequeuer timeoutRequeuer;

    @Autowired
    protected ChatDataService chatDataService;

    @Autowired
    protected SkillRepository skillRepository;

    @Autowired
    protected PlatformTransactionManager transactionManager;

    /**
     * Creates a skill with no agent attached, which is how a real catalog entry looks
     * between "supervisor defined the skill" and "an agent has it". The customer request
     * must then be accepted and left WAITING rather than rejected as unknown.
     */
    protected void createUnstaffedSkill(String name) {
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> skillRepository.insertIfAbsent(UUID.randomUUID(), name));
    }

    protected void resetRoutingState() {
        jdbcTemplate.update("delete from chat_sessions");
        jdbcTemplate.update("update agents set active_chats = 0");
    }

    protected Customer newCustomer() throws Exception {
        String email = uniqueEmail("customer");
        MvcResult registered = mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isCreated())
                .andReturn();
        String token = JsonPath.read(registered.getResponse().getContentAsString(), "$.accessToken");

        MvcResult me = mockMvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        UUID id = UUID.fromString(JsonPath.read(me.getResponse().getContentAsString(), "$.id"));
        return new Customer(id, email, token);
    }

    protected String newSupervisorToken() throws Exception {
        String email = uniqueEmail("supervisor");
        accountProvisioningService.createUser(email, PASSWORD, Role.SUPERVISOR, "Test Supervisor");
        return login(email, PASSWORD);
    }

    protected AgentAccount availableAgent(String skill, int capacity) throws Exception {
        String email = uniqueEmail("agent");
        AgentResponse provisioned = agentProvisioningService.provision(
                new ProvisionAgentRequest(email, PASSWORD, "Agent " + email, capacity, List.of(skill)));
        agentRepository.updateStatus(provisioned.id(), AgentStatus.AVAILABLE);
        return new AgentAccount(provisioned.id(), email);
    }

    protected String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    protected UUID createChat(String customerToken, String requiredSkill, Integer priority) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        if (requiredSkill != null) {
            body.put("requiredSkill", requiredSkill);
        }
        if (priority != null) {
            body.put("priority", priority);
        }
        MvcResult result = mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(customerToken))
                        .contentType(APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    protected ChatStatus chatStatus(UUID chatId) {
        ChatSession chat = chatSessionRepository.findById(chatId)
                .orElseThrow(() -> new AssertionError("Chat not found: " + chatId));
        return chat.getStatus();
    }

    protected int activeChats(UUID agentId) {
        return agentRepository.findById(agentId)
                .orElseThrow(() -> new AssertionError("Agent not found: " + agentId))
                .getActiveChats();
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    protected record Customer(UUID id, String email, String token) {
    }

    protected record AgentAccount(UUID id, String email) {
    }

    /**
     * Creates a waiting chat without attempting assignment. The concurrency test needs
     * every chat in place before its threads start, so it cannot use the endpoint, which
     * assigns synchronously.
     */
    protected UUID createWaitingChatDirectly(UUID customerId, String skill) {
        return chatDataService.createWaiting(customerId, new CreateChatRequest(skill, 3));
    }
}
