package com.kit.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class EndToEndWorkflowTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;

    @Test
    void fullCreateClassifyAssignSimilarRagResolveApproveFlow() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp = createUser("e2e-emp-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User agent = createUser("e2e-agt-" + s + "@example.com", "Pass1234!", Role.SUPPORT_AGENT);
        User admin = createUser("e2e-adm-" + s + "@example.com", "Pass1234!", Role.ADMIN);

        String empToken = login(emp.getEmail(), "Pass1234!");
        String agentToken = login(agent.getEmail(), "Pass1234!");
        String adminToken = login(admin.getEmail(), "Pass1234!");

        float[] vec = new float[768];
        vec[0] = 1.0f;
        when(embeddingModel.embed(anyString())).thenReturn(vec);

        // Upload runbook as ADMIN
        MockMultipartFile runbook = new MockMultipartFile(
                "file", "payment-api-runbook.md", "text/markdown",
                "# Payment Runbook\nVerify PAYMENT_GATEWAY_URL and roll back payment-api.".getBytes(StandardCharsets.UTF_8));
        MvcResult upRes = mockMvc.perform(multipart("/api/knowledge/sources").file(runbook)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        String sourceId = objectMapper.readTree(upRes.getResponse().getContentAsString()).get("id").asText();

        // 1. Employee creates incident
        MvcResult createRes = mockMvc.perform(post("/api/incidents")
                        .header("Authorization", "Bearer " + empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Checkout returns 500",
                                "description", "Payment API fails after release",
                                "affectedService", "payment-api"))))
                .andExpect(status().isCreated())
                .andReturn();
        String incId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Classify & accept
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("""
                        {"category":"APPLICATION","severity":"CRITICAL","priority":"P1","affectedService":"payment-api","suggestedDepartment":"Platform Engineering","confidence":0.95,"shortSummary":"Payment 500","rationale":"HTTP 500 on checkout"}
                        """);
        MvcResult clsRes = mockMvc.perform(post("/api/incidents/" + incId + "/ai/classify")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andReturn();
        String clsId = objectMapper.readTree(clsRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/incidents/" + incId + "/ai/suggestions/" + clsId + "/review")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("accept", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 3. Assign & embed & similar search
        mockMvc.perform(post("/api/incidents/" + incId + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("agentId", agent.getId().toString()))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/incidents/" + incId + "/embed")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/incidents/similar").param("query", "payment fails")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].incidentId").value(incId));

        // 4. RAG assist
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("""
                        {"probableCauses":[{"cause":"Missing config","likelihood":"HIGH","evidenceSourceIds":["%s"]}],"recommendedSteps":[{"step":"Roll back payment-api","sourceIds":["%s"]}],"verificationChecks":["Check /actuator/health"],"riskNotes":[],"insufficientContext":false}
                        """.formatted(sourceId, sourceId));
        mockMvc.perform(post("/api/incidents/" + incId + "/ai/resolution-assist")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citations[0].sourceId").value(sourceId));

        // 5. Transition to IN_PROGRESS -> RESOLVED -> Admin approves for knowledge reuse
        mockMvc.perform(post("/api/incidents/" + incId + "/status")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "IN_PROGRESS"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/incidents/" + incId + "/status")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "RESOLVED",
                                "resolutionNotes", "Rolled back payment-api to stable tag."))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/incidents/" + incId + "/resolution-review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true, "reviewNotes", "Verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolutionApprovalStatus").value("APPROVED"));
    }

    private User createUser(String email, String rawPassword, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName("Test " + role.name());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }

    private String login(String email, String rawPassword) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", rawPassword))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
