package com.kit.incident.incident.dto;

import jakarta.validation.constraints.Size;
import java.util.UUID;

public record AssignIncidentRequest(
        UUID agentId,
        UUID teamId,
        @Size(max = 500, message = "Reason must be at most 500 characters")
        String reason
) {
}
