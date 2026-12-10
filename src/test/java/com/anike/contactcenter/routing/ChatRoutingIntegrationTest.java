package com.anike.contactcenter.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anike.contactcenter.routing.domain.ChatStatus;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class ChatRoutingIntegrationTest extends RoutingTestSupport {

    @BeforeEach
    void reset() {
        resetRoutingState();
    }

    @Test
    void chatIsAssignedToTheMatchingAgentThenAcceptedAndClosed() throws Exception {
        String skill = "Billing-" + UUID.randomUUID();
        AgentAccount agent = availableAgent(skill, 2);
        Customer customer = newCustomer();

        MvcResult created = mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(customer.token()))
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("requiredSkill", skill, "priority", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.assignedAgentId").value(agent.id().toString()))
                .andExpect(jsonPath("$.requiredSkill").value(skill))
                .andExpect(jsonPath("$.priority").value(1))
                .andExpect(jsonPath("$.assignedAt").isNotEmpty())
                .andExpect(jsonPath("$.acceptDeadline").isNotEmpty())
                .andReturn();
        UUID chatId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));

        assertThat(activeChats(agent.id())).isEqualTo(1);

        String agentToken = login(agent.email(), PASSWORD);
        mockMvc.perform(post("/api/chats/" + chatId + "/accept")
                        .header("Authorization", bearer(agentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.acceptedAt").isNotEmpty())
                .andExpect(jsonPath("$.acceptDeadline").doesNotExist());

        mockMvc.perform(get("/api/chats/" + chatId).header("Authorization", bearer(agentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/chats/" + chatId + "/close")
                        .header("Authorization", bearer(customer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());

        assertThat(activeChats(agent.id())).isZero();
        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.CLOSED);
    }

    @Test
    void chatStaysWaitingWhenNoAgentHasTheSkillAndDefaultsToPriorityThree() throws Exception {
        availableAgent("Other-" + UUID.randomUUID(), 1);
        Customer customer = newCustomer();
        String unstaffedSkill = "Unstaffed-" + UUID.randomUUID();
        createUnstaffedSkill(unstaffedSkill);

        MvcResult created = mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(customer.token()))
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("requiredSkill", unstaffedSkill))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.priority").value(3))
                .andExpect(jsonPath("$.assignedAgentId").doesNotExist())
                .andExpect(jsonPath("$.assignedAt").doesNotExist())
                .andReturn();
        UUID chatId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));

        assertThat(chatStatus(chatId)).isEqualTo(ChatStatus.WAITING);

        mockMvc.perform(get("/api/chats/" + chatId).header("Authorization", bearer(customer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"));
    }

    @Test
    void unknownSkillIsRejected() throws Exception {
        Customer customer = newCustomer();

        mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(customer.token()))
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("requiredSkill", "missing-" + UUID.randomUUID()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void theSkillCatalogListsExistingSkillNamesForAnySignedInUser() throws Exception {
        String skill = "Catalog-" + UUID.randomUUID();
        createUnstaffedSkill(skill);

        MvcResult catalog = mockMvc.perform(get("/api/skills")
                        .header("Authorization", bearer(newCustomer().token())))
                .andExpect(status().isOk())
                .andReturn();
        List<String> names = JsonPath.read(catalog.getResponse().getContentAsString(), "$[*].name");
        assertThat(names).contains(skill);

        mockMvc.perform(get("/api/skills"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheAssignedAgentCanAccept() throws Exception {
        String skill = "Accept-" + UUID.randomUUID();
        AgentAccount first = availableAgent(skill, 1);
        AgentAccount second = availableAgent(skill, 1);
        Customer customer = newCustomer();

        MvcResult created = mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(customer.token()))
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("requiredSkill", skill))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andReturn();
        String assignedAgentId = JsonPath.read(created.getResponse().getContentAsString(), "$.assignedAgentId");
        UUID chatId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));

        AgentAccount assigned = first.id().toString().equals(assignedAgentId) ? first : second;
        AgentAccount other = assigned == first ? second : first;

        mockMvc.perform(post("/api/chats/" + chatId + "/accept")
                        .header("Authorization", bearer(login(other.email(), PASSWORD))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/chats/" + chatId + "/accept")
                        .header("Authorization", bearer(login(assigned.email(), PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void aCustomerCannotReadOrCloseAnotherCustomersChatButASupervisorCan() throws Exception {
        String skill = "Private-" + UUID.randomUUID();
        availableAgent(skill, 1);
        Customer alice = newCustomer();
        Customer bob = newCustomer();
        UUID chatId = createChat(alice.token(), skill, 2);

        mockMvc.perform(get("/api/chats/" + chatId).header("Authorization", bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/chats/" + chatId + "/close")
                        .header("Authorization", bearer(bob.token())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/chats/" + chatId)
                        .header("Authorization", bearer(newSupervisorToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(alice.id().toString()));
    }

    @Test
    void waitingListIsSupervisorOnlyAndOrderedByPriority() throws Exception {
        String unstaffedSkill = "Queue-" + UUID.randomUUID();
        createUnstaffedSkill(unstaffedSkill);
        Customer customer = newCustomer();
        List<UUID> chatIds = new ArrayList<>();
        for (int priority : new int[] {5, 1, 4, 2}) {
            chatIds.add(createChat(customer.token(), unstaffedSkill, priority));
        }

        MvcResult waiting = mockMvc.perform(get("/api/chats/waiting")
                        .header("Authorization", bearer(newSupervisorToken())))
                .andExpect(status().isOk())
                .andReturn();
        List<Integer> priorities = JsonPath.read(waiting.getResponse().getContentAsString(), "$[*].priority");
        assertThat(priorities).containsExactly(1, 2, 4, 5);

        mockMvc.perform(get("/api/chats/waiting")
                        .header("Authorization", bearer(customer.token())))
                .andExpect(status().isForbidden());

        assertThat(chatIds).hasSize(4);
    }

    @Test
    void anAgentReadsOnlyItsOwnInProgressChats() throws Exception {
        String skill = "Own-" + UUID.randomUUID();
        AgentAccount first = availableAgent(skill, 2);
        AgentAccount second = availableAgent(skill, 2);
        Customer customer = newCustomer();

        MvcResult created = mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(customer.token()))
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("requiredSkill", skill))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID chatId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        String assignedAgentId = JsonPath.read(created.getResponse().getContentAsString(), "$.assignedAgentId");

        AgentAccount assigned = first.id().toString().equals(assignedAgentId) ? first : second;
        AgentAccount other = assigned == first ? second : first;
        String assignedToken = login(assigned.email(), PASSWORD);

        mockMvc.perform(get("/api/chats/mine").header("Authorization", bearer(assignedToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(chatId.toString()))
                .andExpect(jsonPath("$[0].acceptDeadline").isNotEmpty());

        mockMvc.perform(get("/api/chats/mine")
                        .header("Authorization", bearer(login(other.email(), PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/chats/mine")
                        .header("Authorization", bearer(newSupervisorToken())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/chats/" + chatId + "/accept")
                        .header("Authorization", bearer(assignedToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/chats/mine").header("Authorization", bearer(assignedToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].acceptDeadline").doesNotExist());
    }

    @Test
    void anAgentReadsItsOwnProfileAndNobodyElseDoes() throws Exception {
        String skill = "Self-" + UUID.randomUUID();
        AgentAccount agent = availableAgent(skill, 3);

        mockMvc.perform(get("/api/agents/me")
                        .header("Authorization", bearer(login(agent.email(), PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(agent.id().toString()))
                .andExpect(jsonPath("$.capacity").value(3))
                .andExpect(jsonPath("$.skills[0]").value(skill));

        mockMvc.perform(get("/api/agents/me")
                        .header("Authorization", bearer(newCustomer().token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyCustomersCanCreateChats() throws Exception {
        String supervisorToken = newSupervisorToken();

        mockMvc.perform(post("/api/chats")
                        .header("Authorization", bearer(supervisorToken))
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("priority", 3))))
                .andExpect(status().isForbidden());
    }

    @Test
    void closingAWaitingChatDoesNotTouchAgentCapacity() throws Exception {
        String unstaffedSkill = "Cancel-" + UUID.randomUUID();
        createUnstaffedSkill(unstaffedSkill);
        Customer customer = newCustomer();
        UUID chatId = createChat(customer.token(), unstaffedSkill, 1);

        mockMvc.perform(post("/api/chats/" + chatId + "/close")
                        .header("Authorization", bearer(customer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mockMvc.perform(post("/api/chats/" + chatId + "/close")
                        .header("Authorization", bearer(customer.token())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }
}
