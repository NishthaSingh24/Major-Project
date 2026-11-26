package com.kit.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.repository.IncidentRepository;
import com.kit.incident.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class AiClassificationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;

    @Test
    void validResponseIsStoredAsPendingAndHumanCanAccept() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp = createUser("ai-emp-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User agent = createUser("ai-agt-" + s + "@example.com", "Pass1234!", Role.SUPPORT_AGENT);
        Incident incident = createIncident(emp, "Payment HTTP 500", "Checkout fails after release");

        String agentToken = login(agent.getEmail(), "Pass1234!");
        String empToken = login(emp.getEmail(), "Pass1234!");

        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("""
                        {
                          "category": "APPLICATION",
                          "severity": "CRITICAL",
                          "priority": "P1",
                          "affectedService": "payment-api",
                          "suggestedDepartment": "Platform Engineering",
                          "confidence": 0.91,
                          "shortSummary": "Payment API returning HTTP 500 on checkout.",
                          "rationale": "Checkout fails with 500 immediately after deployment."
                        }
                        """);

        // Employee forbidden from triggering AI classify or AI health
        mockMvc.perform(post("/api/incidents/" + incident.getId() + "/ai/classify")
                        .header("Authorization", "Bearer " + empToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/ai/health")
                        .header("Authorization", "Bearer " + empToken))
                .andExpect(status().isForbidden());

        // Agent triggers classification -> PENDING suggestion, incident not auto-modified yet
        MvcResult classifyRes = mockMvc.perform(post("/api/incidents/" + incident.getId() + "/ai/classify")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.payload.category").value("APPLICATION"))
                .andExpect(jsonPath("$.payload.priority").value("P1"))
                .andExpect(jsonPath("$.payload.fallback").value(false))
                .andReturn();

        String suggestionId = objectMapper.readTree(classifyRes.getResponse().getContentAsString()).get("id").asText();
        Incident beforeAccept = incidentRepository.findById(incident.getId()).orElseThrow();
        assertThat(beforeAccept.getPriority()).isEqualTo(IncidentPriority.P3);

        // Agent accepts suggestion -> incident updated
        mockMvc.perform(post("/api/incidents/" + incident.getId() + "/ai/suggestions/" + suggestionId + "/review")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("accept", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        Incident afterAccept = incidentRepository.findById(incident.getId()).orElseThrow();
        assertThat(afterAccept.getPriority()).isEqualTo(IncidentPriority.P1);
        assertThat(afterAccept.getSeverity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(afterAccept.getCategory()).isEqualTo("APPLICATION");
    }

    @Test
    void malformedJsonInvalidEnumAndTimeoutTriggerRuleBasedFallback() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp = createUser("ai-fb-emp-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User agent = createUser("ai-fb-agt-" + s + "@example.com", "Pass1234!", Role.SUPPORT_AGENT);
        Incident incident = createIncident(emp, "VPN disconnect", "Corporate VPN drops every 10 minutes");
        String agentToken = login(agent.getEmail(), "Pass1234!");

        // 1. Malformed JSON
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("not valid json at all");
        mockMvc.perform(post("/api/incidents/" + incident.getId() + "/ai/classify")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FALLBACK"))
                .andExpect(jsonPath("$.payload.fallback").value(true))
                .andExpect(jsonPath("$.payload.category").value("NETWORK"));

        // 2. Invalid enum value
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("""
                        {"category":"NETWORK","severity":"HIGH","priority":"P99","confidence":0.8}
                        """);
        mockMvc.perform(post("/api/incidents/" + incident.getId() + "/ai/classify")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FALLBACK"))
                .andExpect(jsonPath("$.payload.fallback").value(true));

        // 3. Timeout / unavailable model
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenThrow(new RuntimeException("Connection refused: Ollama down"));
        mockMvc.perform(post("/api/incidents/" + incident.getId() + "/ai/classify")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FALLBACK"))
                .andExpect(jsonPath("$.modelName").value("rule-based-fallback"));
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
        inc.setReferenceCode("INC-AI-" + System.nanoTime());
        inc.setTitle(title);
        inc.setDescription(description);
        inc.setStatus(IncidentStatus.NEW);
        inc.setPriority(IncidentPriority.P3);
        inc.setSeverity(IncidentSeverity.MEDIUM);
        inc.setReporter(reporter);
        return incidentRepository.save(inc);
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
