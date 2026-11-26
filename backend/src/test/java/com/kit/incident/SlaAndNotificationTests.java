package com.kit.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kit.incident.domain.entity.IncidentSlaRecord;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.domain.enums.SlaStatus;
import com.kit.incident.repository.IncidentSlaRecordRepository;
import com.kit.incident.repository.NotificationRepository;
import com.kit.incident.repository.UserRepository;
import com.kit.incident.sla.SlaService;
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

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class SlaAndNotificationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private IncidentSlaRecordRepository slaRecordRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SlaService slaService;

    @Test
    void p1DeadlinesAreCalculatedInUtcAndEscalationIsIdempotent() throws Exception {
        String s = String.valueOf(System.nanoTime());
        User emp = createUser("sla-emp-" + s + "@example.com", "Pass1234!", Role.EMPLOYEE);
        User admin = createUser("sla-adm-" + s + "@example.com", "Pass1234!", Role.ADMIN);

        String empToken = login(emp.getEmail(), "Pass1234!");
        String adminToken = login(admin.getEmail(), "Pass1234!");

        MvcResult createRes = mockMvc.perform(post("/api/incidents")
                        .header("Authorization", "Bearer " + empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "P1 Payment outage",
                                "description", "All checkout requests failing",
                                "priority", "P1"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        UUID incidentId = UUID.fromString(objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText());
        IncidentSlaRecord record = slaRecordRepository.findByIncidentId(incidentId).orElseThrow();

        // P1: 15 min response, 120 min resolution
        assertThat(Duration.between(record.getIncident().getCreatedAt(), record.getResponseDueAt()).toMinutes()).isEqualTo(15);
        assertThat(Duration.between(record.getIncident().getCreatedAt(), record.getResolutionDueAt()).toMinutes()).isEqualTo(120);
        assertThat(record.getStatus()).isEqualTo(SlaStatus.ON_TRACK);

        // Employee cannot invoke dev run-now endpoint (403)
        mockMvc.perform(post("/api/dev/sla/run-now")
                        .header("Authorization", "Bearer " + empToken))
                .andExpect(status().isForbidden());

        // Advance time to 10 minutes before resolution due (within 25% at-risk window)
        Instant atRiskTime = record.getIncident().getCreatedAt().plus(100, ChronoUnit.MINUTES);
        // Simulate first response so only resolution window is evaluated for AT_RISK
        record.setFirstRespondedAt(record.getIncident().getCreatedAt().plus(2, ChronoUnit.MINUTES));
        slaRecordRepository.save(record);

        slaService.evaluateOpenSlasAt(atRiskTime);
        IncidentSlaRecord afterAtRisk = slaRecordRepository.findByIncidentId(incidentId).orElseThrow();
        assertThat(afterAtRisk.getStatus()).isEqualTo(SlaStatus.AT_RISK);

        // Advance time past resolutionDueAt (breach + escalation)
        long unreadBefore = notificationRepository.countByRecipientIdAndReadFalse(admin.getId());
        Instant breachTime = record.getResolutionDueAt().plus(5, ChronoUnit.MINUTES);
        slaService.evaluateOpenSlasAt(breachTime);
        long unreadAfterFirst = notificationRepository.countByRecipientIdAndReadFalse(admin.getId());

        IncidentSlaRecord afterBreach = slaRecordRepository.findByIncidentId(incidentId).orElseThrow();
        assertThat(afterBreach.getStatus()).isEqualTo(SlaStatus.BREACHED);
        assertThat(afterBreach.isEscalated()).isTrue();
        assertThat(afterBreach.getEscalatedAt()).isEqualTo(breachTime);
        assertThat(unreadAfterFirst).isEqualTo(unreadBefore + 1);

        // Run escalation a second time -> idempotent, no duplicate notification!
        slaService.evaluateOpenSlasAt(breachTime.plus(5, ChronoUnit.MINUTES));
        long unreadAfterSecond = notificationRepository.countByRecipientIdAndReadFalse(admin.getId());
        assertThat(unreadAfterSecond).isEqualTo(unreadAfterFirst);

        // Admin can read notifications and mark all as read
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].read").value(false));

        mockMvc.perform(post("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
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
