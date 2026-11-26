package com.kit.incident.ai;

import com.kit.incident.ai.dto.ClassificationOutput;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Deterministic keyword-based fallback classifier used when Ollama is unavailable,
 * times out, or returns invalid structured output.
 */
@Component
public class RuleBasedIncidentClassifier {

    public ClassificationOutput classify(Incident incident) {
        String text = ((incident.getTitle() != null ? incident.getTitle() : "") + " "
                + (incident.getDescription() != null ? incident.getDescription() : "") + " "
                + (incident.getAffectedService() != null ? incident.getAffectedService() : ""))
                .toLowerCase(Locale.ROOT);

        IncidentCategory category = detectCategory(text);
        IncidentSeverity severity = detectSeverity(text);
        IncidentPriority priority = mapPriority(severity);
        String service = incident.getAffectedService() != null && !incident.getAffectedService().isBlank()
                ? incident.getAffectedService()
                : inferService(category);
        String department = inferDepartment(category);

        String title = incident.getTitle() != null ? incident.getTitle().trim() : "Incident";
        String summary = title.length() > 120 ? title.substring(0, 117) + "..." : title;

        return new ClassificationOutput(
                category,
                severity,
                priority,
                service,
                department,
                0.55,
                summary,
                "Rule-based fallback classification applied based on incident keywords."
        );
    }

    private IncidentCategory detectCategory(String text) {
        if (containsAny(text, "database", "postgres", "sql", "deadlock", "connection pool", "db ")) {
            return IncidentCategory.DATABASE;
        }
        if (containsAny(text, "vpn", "dns", "network", "firewall", "latency", "packet", "gateway")) {
            return IncidentCategory.NETWORK;
        }
        if (containsAny(text, "sso", "login", "auth", "token", "password", "401", "403", "oauth")) {
            return IncidentCategory.AUTH;
        }
        if (containsAny(text, "cpu", "disk", "memory", "oom", "kubernetes", "docker", "server down")) {
            return IncidentCategory.INFRASTRUCTURE;
        }
        if (containsAny(text, "500", "api", "payment", "checkout", "exception", "timeout", "bug", "crash")) {
            return IncidentCategory.APPLICATION;
        }
        return IncidentCategory.OTHER;
    }

    private IncidentSeverity detectSeverity(String text) {
        if (containsAny(text, "outage", "down", "critical", "all users", "500", "payment", "checkout")) {
            return IncidentSeverity.CRITICAL;
        }
        if (containsAny(text, "fail", "error", "disconnect", "timeout", "broken", "unable")) {
            return IncidentSeverity.HIGH;
        }
        if (containsAny(text, "slow", "intermittent", "warning")) {
            return IncidentSeverity.MEDIUM;
        }
        return IncidentSeverity.LOW;
    }

    private IncidentPriority mapPriority(IncidentSeverity severity) {
        return switch (severity) {
            case CRITICAL -> IncidentPriority.P1;
            case HIGH -> IncidentPriority.P2;
            case MEDIUM -> IncidentPriority.P3;
            case LOW -> IncidentPriority.P4;
        };
    }

    private String inferService(IncidentCategory category) {
        return switch (category) {
            case DATABASE -> "postgresql-cluster";
            case NETWORK -> "corporate-network";
            case AUTH -> "identity-sso";
            case INFRASTRUCTURE -> "core-infrastructure";
            case APPLICATION -> "core-application";
            case OTHER -> "general-it";
        };
    }

    private String inferDepartment(IncidentCategory category) {
        return switch (category) {
            case DATABASE, APPLICATION, INFRASTRUCTURE -> "Platform Engineering";
            case NETWORK -> "Network Operations";
            case AUTH -> "Identity & Access";
            case OTHER -> "IT Service Desk";
        };
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }
}
