package com.anike.contactcenter.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anike.contactcenter.AbstractIntegrationTest;
import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.service.AccountProvisioningService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class AuthIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountProvisioningService accountProvisioningService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void infrastructureIsReal() throws Exception {
        assertThat(redisTemplate.getConnectionFactory().getConnection().ping()).isEqualTo("PONG");
        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        // Every migration on the classpath applied exactly once, so adding V5 does not
        // mean editing an assertion in an unrelated test.
        int migrationsOnClasspath = new PathMatchingResourcePatternResolver()
                .getResources("classpath:db/migration/V*.sql").length;
        assertThat(appliedMigrations).isEqualTo(migrationsOnClasspath);
    }

    @Test
    void registerCreatesCustomerSetsRefreshCookieAndOmitsRefreshTokenFromBody() throws Exception {
        String email = uniqueEmail("customer");

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email.toUpperCase(Locale.ROOT), "password", PASSWORD))))
                .andExpect(status().isCreated())
                .andExpect(cookie().exists("cc_refresh"))
                .andExpect(cookie().httpOnly("cc_refresh", true))
                .andExpect(cookie().path("cc_refresh", "/api/auth"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain(PASSWORD);
        assertThat(readAccessToken(result)).isNotBlank();

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + readAccessToken(result)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value(localPart(email)))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void registrationKeepsAnExplicitDisplayName() throws Exception {
        String email = uniqueEmail("named");

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD, "displayName", "Ada Lovelace"))))
                .andExpect(status().isCreated())
                .andReturn();

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + readAccessToken(result)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Ada Lovelace"));
    }

    @Test
    void duplicateRegistrationReturnsConflict() throws Exception {
        String email = uniqueEmail("duplicate");
        register(email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void shortPasswordFailsValidation() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", uniqueEmail("short"), "password", "too-short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
    }

    @Test
    void wrongPasswordReturnsTheSameErrorAsUnknownEmail() throws Exception {
        String email = uniqueEmail("login");
        register(email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "definitely-wrong-pw"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", uniqueEmail("missing"), "password", "definitely-wrong-pw"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401WithTheStandardErrorShape() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/me"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void customerCallingSupervisorEndpointReturns403AndSupervisorSucceeds() throws Exception {
        String customerEmail = uniqueEmail("customer-403");
        register(customerEmail);

        mockMvc.perform(post("/api/agents")
                        .header("Authorization", "Bearer " + accessTokenFor(customerEmail, PASSWORD))
                        .contentType(APPLICATION_JSON)
                        .content(json(agentRequest(uniqueEmail("agent-denied")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        String supervisorEmail = uniqueEmail("supervisor");
        accountProvisioningService.createUser(supervisorEmail, PASSWORD, Role.SUPERVISOR, null);

        mockMvc.perform(post("/api/agents")
                        .header("Authorization", "Bearer " + accessTokenFor(supervisorEmail, PASSWORD))
                        .contentType(APPLICATION_JSON)
                        .content(json(agentRequest(uniqueEmail("agent-created")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OFFLINE"))
                .andExpect(jsonPath("$.capacity").value(3))
                .andExpect(jsonPath("$.displayName").value("Provisioned Agent"))
                .andExpect(jsonPath("$.skills.length()").value(2))
                .andExpect(jsonPath("$.email").value(org.hamcrest.Matchers.startsWith("agent-created-")))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void skillNamesAreDeduplicatedCaseInsensitively() throws Exception {
        String supervisorEmail = uniqueEmail("supervisor-skills");
        accountProvisioningService.createUser(supervisorEmail, PASSWORD, Role.SUPERVISOR, null);

        String skill = "Priority-" + UUID.randomUUID();
        Map<String, Object> request = Map.of(
                "email", uniqueEmail("agent-skills"),
                "password", PASSWORD,
                "capacity", 2,
                "skills", List.of(skill, skill.toLowerCase(Locale.ROOT)));

        mockMvc.perform(post("/api/agents")
                        .header("Authorization", "Bearer " + accessTokenFor(supervisorEmail, PASSWORD))
                        .contentType(APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.skills.length()").value(1));
    }

    private static Map<String, Object> agentRequest(String email) {
        return Map.of(
                "email", email,
                "password", PASSWORD,
                "displayName", "Provisioned Agent",
                "capacity", 3,
                "skills", List.of("Billing", "Technical"));
    }

    private void register(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isCreated());
    }

    private String accessTokenFor(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return readAccessToken(result);
    }

    private static String readAccessToken(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static String localPart(String email) {
        return email.substring(0, email.indexOf('@'));
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }
}
