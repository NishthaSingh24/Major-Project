package com.kit.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kit.incident.domain.entity.AiSuggestion;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.*;
import com.kit.incident.repository.*;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class ResolutionFeedbackLoopTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private KnowledgeSourceRepository knowledgeSourceRepository;
    @Autowired private AiSuggestionRepository aiSuggestionRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;

    @Test
    void onlyApprovedResolutionsEnterTrustedKnowledgeAndReopenPreservesHistory() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp = createUser("p9-emp-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User agent = createUser("p9-agt-" + s + "@example.com", "Pass1234!", Role.SUPPORT_AGENT);
        User admin = createUser("p9-adm-" + s + "@example.com", "Pass1234!", Role.ADMIN);

        String agentToken = login(agent.getEmail(), "Pass1234!");
        String adminToken = login(admin.getEmail(), "Pass1234!");

        float[] rejectedVec = unitVector(768, 2);
        float[] approvedVec = unitVector(768, 3);

        when(embeddingModel.embed(contains("Rejected SSO"))).thenReturn(rejectedVec);
        when(embeddingModel.embed(contains("Approved DB Pool"))).thenReturn(approvedVec);
        when(embeddingModel.embed(contains("New DB Pool"))).thenReturn(approvedVec);

        // 1. Resolve incident A and REJECT its resolution -> must NOT be indexed or retrieved
        Incident rejectedInc = createResolvedIncident(emp, "Rejected SSO issue", "Try clearing browser cache", "RESOLVED");
        mockMvc.perform(post("/api/incidents/" + rejectedInc.getId() + "/resolution-review")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/incidents/" + rejectedInc.getId() + "/resolution-review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", false,
                                "reviewNotes", "Too vague"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolutionApprovalStatus").value("REJECTED"));

        assertThat(knowledgeSourceRepository.findByIncidentIdAndSourceType(
                rejectedInc.getId(), KnowledgeSourceType.RESOLVED_INCIDENT)).isEmpty();

        // 2. Resolve incident B and APPROVE its resolution -> indexed as RESOLVED_INCIDENT
        Incident approvedInc = createResolvedIncident(emp,
                "Approved DB Pool exhaustion",
                "Increased Hikari maximum-pool-size and fixed unclosed read-only transaction.",
                "RESOLVED");

        mockMvc.perform(post("/api/incidents/" + approvedInc.getId() + "/resolution-review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "reviewNotes", "Verified fix"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolutionApprovalStatus").value("APPROVED"));

        var source = knowledgeSourceRepository.findByIncidentIdAndSourceType(
                approvedInc.getId(), KnowledgeSourceType.RESOLVED_INCIDENT).orElseThrow();
        assertThat(source.getIngestionStatus()).isEqualTo(KnowledgeIngestionStatus.INDEXED);

        // 3. New semantically similar incident retrieves and cites the approved resolution
        Incident newInc = createIncident(emp, "New DB Pool timeout", "HikariPool connection timeout in order-service");
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("""
                        {
                          "probableCauses": [{"cause": "Connection leak or small Hikari pool", "likelihood": "HIGH", "evidenceSourceIds": ["%s"]}],
                          "recommendedSteps": [{"step": "Check unclosed transactions and Hikari pool size", "sourceIds": ["%s"]}],
                          "verificationChecks": ["Monitor Hikari active connections"],
                          "riskNotes": [],
                          "insufficientContext": false
                        }
                        """.formatted(source.getId(), source.getId()));

        mockMvc.perform(post("/api/incidents/" + newInc.getId() + "/ai/resolution-assist")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citations[0].sourceId").value(source.getId().toString()))
                .andExpect(jsonPath("$.citations[0].type").value("RESOLVED_INCIDENT"));

        // 4. Reopening an incident preserves prior AI suggestions
        AiSuggestion prior = new AiSuggestion();
        prior.setIncident(approvedInc);
        prior.setSuggestionType(AiSuggestionType.CLASSIFICATION);
        prior.setModelName("qwen2.5:1.5b");
        prior.setPayload(Map.of("category", "DATABASE"));
        prior.setStatus(AiSuggestionStatus.ACCEPTED);
        aiSuggestionRepository.saveAndFlush(prior);

        mockMvc.perform(post("/api/incidents/" + approvedInc.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "IN_PROGRESS"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        assertThat(aiSuggestionRepository.findByIncidentIdOrderByCreatedAtDesc(approvedInc.getId())).isNotEmpty();
    }

    private float[] unitVector(int dim, int hotIndex) {
        float[] v = new float[dim];
        v[hotIndex] = 1.0f;
        return v;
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

    private Incident createIncident(User reporter, String title, String description) {
        Incident inc = new Incident();
        inc.setReferenceCode("INC-P9-" + System.nanoTime());
        inc.setTitle(title);
        inc.setDescription(description);
        inc.setStatus(IncidentStatus.NEW);
        inc.setPriority(IncidentPriority.P2);
        inc.setSeverity(IncidentSeverity.HIGH);
        inc.setReporter(reporter);
        return incidentRepository.saveAndFlush(inc);
    }

    private Incident createResolvedIncident(User reporter, String title, String notes, String status) {
        Incident inc = new Incident();
        inc.setReferenceCode("INC-P9R-" + System.nanoTime());
        inc.setTitle(title);
        inc.setDescription(title + " details");
        inc.setStatus(IncidentStatus.valueOf(status));
        inc.setPriority(IncidentPriority.P2);
        inc.setSeverity(IncidentSeverity.HIGH);
        inc.setReporter(reporter);
        inc.setResolutionNotes(notes);
        return incidentRepository.saveAndFlush(inc);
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
