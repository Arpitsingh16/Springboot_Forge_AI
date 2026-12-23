package com.lovable.builder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lovable.builder.billing.entity.BillingInterval;
import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.billing.repository.PlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BackendIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlanRepository planRepository;

    @BeforeEach
    void seedPlans() {
        if (planRepository.findByNameIgnoreCase("Free").isEmpty()) {
            planRepository.save(Plan.builder()
                    .name("Free")
                    .priceCents(0)
                    .currency("USD")
                    .billingInterval(BillingInterval.FREE)
                    .maxProjects(3)
                    .maxTokensPerDay(25_000)
                    .maxPreviews(1)
                    .unlimitedAi(false)
                    .active(true)
                    .build());
        }
    }

    @Test
    void fullAuthRbacFilesChatPreviewBillingAndUsageFlow() throws Exception {
        // 1. Public plans endpoint works without auth
        mockMvc.perform(get("/api/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Free"));

        // 2. /api/auth/me requires JWT
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // 3. Signup Alice and Bob; verify zero hardcoded userId (each sees own profile)
        JsonNode aliceAuth = signup("alice@example.com", "Alice", "Password123!");
        JsonNode bobAuth = signup("bob@example.com", "Bob", "Password123!");
        String aliceToken = aliceAuth.get("token").asText();
        String aliceRefresh = aliceAuth.get("refreshToken").asText();
        String bobToken = bobAuth.get("token").asText();
        long bobId = bobAuth.get("user").get("id").asLong();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice@example.com"));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("bob@example.com"));

        // 4. Refresh token rotates and invalidates previous token
        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + aliceRefresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        assertThat(refreshResult.getResponse().getContentAsString()).isNotBlank();

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + aliceRefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        // 5. Alice creates project; owner is populated (fixes original null owner bug)
        MvcResult createProject = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Portfolio Builder\",\"isPublic\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner.username").value("alice@example.com"))
                .andReturn();
        long projectId = objectMapper.readTree(createProject.getResponse().getContentAsString()).get("id").asLong();

        // 6. Bob (non-member) gets 404 on private project
        mockMvc.perform(get("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        // 7. Alice invites Bob as VIEWER
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bob@example.com\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectRole").value("VIEWER"));

        // 8. Bob (VIEWER) can read project & members, but gets 403 on mutations
        mockMvc.perform(get("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hijacked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/projects/" + projectId + "/files/index.html")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"<h1>No</h1>\"}"))
                .andExpect(status().isForbidden());

        // 9. Alice promotes Bob to EDITOR; Bob can edit & run AI chat, still cannot delete project
        mockMvc.perform(patch("/api/projects/" + projectId + "/members/" + bobId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"EDITOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectRole").value("EDITOR"));

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // 10. Path traversal rejected
        mockMvc.perform(put("/api/projects/" + projectId + "/files/..%2Fsecret.txt")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"bad\"}"))
                .andExpect(status().isBadRequest());

        // 11. AI Chat generates project files and logs token usage for Bob
        MvcResult sessionRes = mockMvc.perform(post("/api/projects/" + projectId + "/chats")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Landing Page\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(sessionRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/projects/" + projectId + "/chats/" + sessionId + "/messages")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Build a dark modern SaaS landing page\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedFiles[0]").value("index.html"));

        mockMvc.perform(get("/api/projects/" + projectId + "/files")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // 12. Preview lifecycle & usage/billing endpoints
        MvcResult previewRes = mockMvc.perform(post("/api/projects/" + projectId + "/previews")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andReturn();
        long previewId = objectMapper.readTree(previewRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/projects/" + projectId + "/previews/" + previewId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/usage/today").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokensUsed").value(org.hamcrest.Matchers.greaterThan(0)));

        mockMvc.perform(get("/api/usage/limits").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planName").value("Free"));

        mockMvc.perform(get("/api/me/subscription").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.name").value("Free"));

        long freePlanId = planRepository.findByNameIgnoreCase("Free").orElseThrow().getId();
        mockMvc.perform(post("/api/stripe/checkout")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":" + freePlanId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").isNotEmpty());

        mockMvc.perform(post("/api/stripe/portal")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portalUrl").isNotEmpty());

        // 13. OWNER soft-deletes project -> 404 afterwards
        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());
    }

    private JsonNode signup(String email, String name, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + email + "\",\"name\":\"" + name + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
