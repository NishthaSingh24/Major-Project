package com.kit.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class IncidentWorkflowTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void employeeIsolationAndFullLifecycleAndAuditHistory() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp1 = createUser("emp1-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User emp2 = createUser("emp2-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User agent = createUser("agent-" + s + "@example.com", "Pass1234!", Role.SUPPORT_AGENT);
        User admin = createUser("admin-" + s + "@example.com", "Pass1234!", Role.ADMIN);
        User mgmt = createUser("mgmt-" + s + "@example.com", "Pass1234!", Role.MANAGEMENT);

        String emp1Token = login(emp1.getEmail(), "Pass1234!");
        String emp2Token = login(emp2.getEmail(), "Pass1234!");
        String agentToken = login(agent.getEmail(), "Pass1234!");
        String adminToken = login(admin.getEmail(), "Pass1234!");
        String mgmtToken = login(mgmt.getEmail(), "Pass1234!");

        // 1. Employee 1 creates incident
        MvcResult createRes = mockMvc.perform(post("/api/incidents")
                        .header("Authorization", "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Checkout 500 error",
                                "description", "Payment gateway failing after release",
                                "affectedService", "payment-api",
                                "priority", "P1"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andReturn();
        String incidentId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Employee 2 cannot view Employee 1's incident (403)
        mockMvc.perform(get("/api/incidents/" + incidentId)
                        .header("Authorization", "Bearer " + emp2Token))
                .andExpect(status().isForbidden());

        // 3. Management is read-only: can view, cannot create or comment
        mockMvc.perform(get("/api/incidents/" + incidentId)
                        .header("Authorization", "Bearer " + mgmtToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/incidents")
                        .header("Authorization", "Bearer " + mgmtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Should fail",
                                "description", "Management cannot create"))))
                .andExpect(status().isForbidden());

        // 4. Invalid transition NEW -> CLOSED must be rejected (400)
        mockMvc.perform(post("/api/incidents/" + incidentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "CLOSED"))))
                .andExpect(status().isBadRequest());

        // 5. Admin assigns to Support Agent -> status becomes ASSIGNED
        mockMvc.perform(post("/api/incidents/" + incidentId + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "agentId", agent.getId().toString(),
                                "reason", "Assigning to payment on-call"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.assignedAgentId").value(agent.getId().toString()));

        // 6. Support Agent transitions ASSIGNED -> IN_PROGRESS -> RESOLVED -> IN_PROGRESS (reopen) -> RESOLVED -> CLOSED
        transition(incidentId, agentToken, "IN_PROGRESS", null);
        transition(incidentId, agentToken, "RESOLVED", "Rolled back payment-api v2.4");
        transition(incidentId, agentToken, "IN_PROGRESS", null);
        transition(incidentId, agentToken, "RESOLVED", "Applied hotfix v2.4.1");
        transition(incidentId, agentToken, "CLOSED", null);

        // 7. Comments & internal comment visibility
        mockMvc.perform(post("/api/incidents/" + incidentId + "/comments")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Internal debug note",
                                "internal", true))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/incidents/" + incidentId + "/comments")
                        .header("Authorization", "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Confirmed working now",
                                "internal", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internal").value(false));

        mockMvc.perform(get("/api/incidents/" + incidentId + "/comments")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // 8. Audit history recorded (includes SLA_CREATED)
        mockMvc.perform(get("/api/incidents/" + incidentId + "/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(10));
    }

    private void transition(String incidentId, String token, String targetStatus, String notes) throws Exception {
        Map<String, Object> body = notes == null
                ? Map.of("status", targetStatus)
                : Map.of("status", targetStatus, "resolutionNotes", notes);
        mockMvc.perform(post("/api/incidents/" + incidentId + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(targetStatus));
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
