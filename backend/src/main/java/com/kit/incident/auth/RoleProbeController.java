package com.kit.incident.auth;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Minimal role-protected endpoints used to verify server-side RBAC enforcement.
 */
@RestController
public class RoleProbeController {

    @GetMapping("/api/admin/ping")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> adminPing() {
        return Map.of("scope", "ADMIN", "status", "ok");
    }

    @GetMapping("/api/agent/ping")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public Map<String, String> agentPing() {
        return Map.of("scope", "SUPPORT_AGENT", "status", "ok");
    }

    @GetMapping("/api/management/ping")
    @PreAuthorize("hasAnyRole('MANAGEMENT', 'ADMIN')")
    public Map<String, String> managementPing() {
        return Map.of("scope", "MANAGEMENT", "status", "ok");
    }
}
