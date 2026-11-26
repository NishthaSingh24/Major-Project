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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class AuthAndRbacTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void registerCreatesEmployeeOnlyAndHashesPasswordWithBcrypt() throws Exception {
        String email = "new-emp-" + System.nanoTime() + "@example.com";
        String payload = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "fullName", "New Employee",
                "password", "StrongPass123!",
                "role", "ADMIN"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        User saved = userRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(saved.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("StrongPass123!", saved.getPasswordHash())).isTrue();
    }

    @Test
    void wrongPasswordReturns401AndUnauthenticatedMeReturns401() throws Exception {
        createUser("login-test-" + System.nanoTime() + "@example.com", "CorrectPass123!", Role.EMPLOYEE);

        String badLogin = objectMapper.writeValueAsString(Map.of(
                "email", "nonexistent-or-wrong@example.com",
                "password", "WrongPassword!"
        ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLogin))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void roleAccessMatrixIsEnforcedServerSide() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String empToken = loginAndGetToken(createUser("emp-" + suffix + "@example.com", "Pass1234!", Role.EMPLOYEE), "Pass1234!");
        String agentToken = loginAndGetToken(createUser("agent-" + suffix + "@example.com", "Pass1234!", Role.SUPPORT_AGENT), "Pass1234!");
        String mgmtToken = loginAndGetToken(createUser("mgmt-" + suffix + "@example.com", "Pass1234!", Role.MANAGEMENT), "Pass1234!");
        String adminToken = loginAndGetToken(createUser("admin-" + suffix + "@example.com", "Pass1234!", Role.ADMIN), "Pass1234!");

        // /api/auth/me allowed for authenticated user
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + empToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"));

        // EMPLOYEE forbidden on admin, agent, management
        mockMvc.perform(get("/api/admin/ping").header("Authorization", "Bearer " + empToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/agent/ping").header("Authorization", "Bearer " + empToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/management/ping").header("Authorization", "Bearer " + empToken)).andExpect(status().isForbidden());

        // SUPPORT_AGENT allowed on agent, forbidden on admin & management
        mockMvc.perform(get("/api/agent/ping").header("Authorization", "Bearer " + agentToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/ping").header("Authorization", "Bearer " + agentToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/management/ping").header("Authorization", "Bearer " + agentToken)).andExpect(status().isForbidden());

        // MANAGEMENT allowed on management, forbidden on admin & agent
        mockMvc.perform(get("/api/management/ping").header("Authorization", "Bearer " + mgmtToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/ping").header("Authorization", "Bearer " + mgmtToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/agent/ping").header("Authorization", "Bearer " + mgmtToken)).andExpect(status().isForbidden());

        // ADMIN allowed on all three
        mockMvc.perform(get("/api/admin/ping").header("Authorization", "Bearer " + adminToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/agent/ping").header("Authorization", "Bearer " + adminToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/management/ping").header("Authorization", "Bearer " + adminToken)).andExpect(status().isOk());
    }

    private String createUser(String email, String rawPassword, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName("Test " + role.name());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(true);
        userRepository.save(user);
        return email;
    }

    private String loginAndGetToken(String email, String rawPassword) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", rawPassword));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
