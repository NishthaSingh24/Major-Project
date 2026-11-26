package com.kit.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kit.incident.ai.IncidentEmbeddingService;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.repository.IncidentRepository;
import com.kit.incident.repository.UserRepository;
import org.junit.jupiter.api.Test;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class SemanticSearchTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private IncidentEmbeddingService embeddingService;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @Test
    void semanticSearchRespectsPrivacyDeduplicatesAndValidatesDimension() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp1 = createUser("sem-emp1-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User emp2 = createUser("sem-emp2-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User admin = createUser("sem-adm-" + s + "@example.com", "Pass1234!", Role.ADMIN);

        String emp1Token = login(emp1.getEmail(), "Pass1234!");
        String emp2Token = login(emp2.getEmail(), "Pass1234!");
        String adminToken = login(admin.getEmail(), "Pass1234!");

        Incident paymentInc = createIncident(emp1,
                "Payment API returning 500 after deployment",
                "Customers see HTTP 500 errors on payment endpoint after release");
        Incident vpnInc = createIncident(emp1,
                "VPN gateway timeout",
                "Remote workers cannot connect to corporate VPN");

        float[] paymentVec = unitVector(768, 0);
        float[] vpnVec = unitVector(768, 1);

        when(embeddingModel.embed(contains("Payment API"))).thenReturn(paymentVec);
        when(embeddingModel.embed(contains("VPN gateway"))).thenReturn(vpnVec);
        when(embeddingModel.embed("checkout fails with internal server error after release")).thenReturn(paymentVec);

        // First embed persists; second embed with unchanged text skips EmbeddingModel call
        assertThat(embeddingService.embedIncidentIfNeeded(paymentInc.getId())).isTrue();
        assertThat(embeddingService.embedIncidentIfNeeded(paymentInc.getId())).isFalse();
        verify(embeddingModel, times(1)).embed(contains("Payment API"));

        assertThat(embeddingService.embedIncidentIfNeeded(vpnInc.getId())).isTrue();

        // Admin searches with different wording -> retrieves Payment API incident, excludes VPN
        mockMvc.perform(get("/api/incidents/similar")
                        .param("query", "checkout fails with internal server error after release")
                        .param("threshold", "0.80")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiAvailable").value(true))
                .andExpect(jsonPath("$.results[0].incidentId").value(paymentInc.getId().toString()));

        // Employee 1 sees their own incident; Employee 2 must NEVER see Employee 1's private incident
        mockMvc.perform(get("/api/incidents/similar")
                        .param("query", "checkout fails with internal server error after release")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].incidentId").value(paymentInc.getId().toString()));

        mockMvc.perform(get("/api/incidents/similar")
                        .param("query", "checkout fails with internal server error after release")
                        .header("Authorization", "Bearer " + emp2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results").isEmpty());

        // Dimension mismatch is rejected cleanly without truncation/padding
        Incident badDimInc = createIncident(emp1, "Dimension test", "Testing strict 768 dimension");
        when(embeddingModel.embed(contains("Dimension test"))).thenReturn(unitVector(384, 0));
        assertThatThrownBy(() -> embeddingService.embedIncidentIfNeeded(badDimInc.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expected 768");

        // Embedding service unavailable degrades gracefully
        when(embeddingModel.embed(anyString())).thenThrow(new RuntimeException("Ollama offline"));
        mockMvc.perform(get("/api/incidents/similar")
                        .param("query", "some query")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiAvailable").value(false))
                .andExpect(jsonPath("$.results").isEmpty());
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
        inc.setReferenceCode("INC-SEM-" + System.nanoTime());
        inc.setTitle(title);
        inc.setDescription(description);
        inc.setStatus(IncidentStatus.NEW);
        inc.setPriority(IncidentPriority.P3);
        inc.setSeverity(IncidentSeverity.MEDIUM);
        inc.setReporter(reporter);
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
