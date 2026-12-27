package com.mahesh.knowledge;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class KnowledgeAssistantIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isForbidden());
    }

    @Test
    void groundedRagReturnsCitationsAndEnforcesTenantIsolation() throws Exception {
        String bankingToken = login("analyst", "analyst123");
        String engToken = login("engineer", "engineer123");

        // Banking tenant finds banking SOP citations
        MvcResult askRes = mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + bankingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"What is the cooling period for new beneficiaries and dual authorization threshold?","provider":"AUTO"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.citations", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.citations[0].documentTitle", containsString("Payment Authorization")))
                .andReturn();

        String sessionId = objectMapper.readTree(askRes.getResponse().getContentAsString()).get("sessionId").asText();

        // Conversation history persisted for user
        mockMvc.perform(get("/api/chat/sessions/" + sessionId + "/messages")
                        .header("Authorization", "Bearer " + bankingToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Engineering tenant cannot access banking session or banking docs
        mockMvc.perform(get("/api/chat/sessions/" + sessionId + "/messages")
                        .header("Authorization", "Bearer " + engToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/documents")
                        .header("Authorization", "Bearer " + engToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].tenantId", everyItem(is("tenant-engineering"))));
    }

    @Test
    void textIngestionDeduplicatesBySha256AndAbstainsOnUnrelatedQuery() throws Exception {
        String engToken = login("engineer", "engineer123");

        String payload = """
                {"title":"Observability Runbook","content":"Prometheus scrapes Spring Boot actuator endpoints every 15 seconds while Grafana alerts on p99 latency above 450ms."}
                """;

        mockMvc.perform(post("/api/documents/text")
                        .header("Authorization", "Bearer " + engToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.chunkCount").value(greaterThan(0)));

        // Duplicate ingest returns 409 Conflict
        mockMvc.perform(post("/api/documents/text")
                        .header("Authorization", "Bearer " + engToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());

        // Unrelated query abstains instead of hallucinating
        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + engToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"xyzzy quantum pineapple recipe","provider":"AUTO"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(false))
                .andExpect(jsonPath("$.providerUsed").value("GUARDRAIL_ABSTAIN"));
    }
}
