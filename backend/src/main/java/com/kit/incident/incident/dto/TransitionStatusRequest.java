package com.kit.incident.incident.dto;

import com.kit.incident.domain.enums.IncidentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransitionStatusRequest(
        @NotNull(message = "Target status is required")
        IncidentStatus status,

        @Size(max = 5000, message = "Resolution notes must be at most 5000 characters")
        String resolutionNotes
) {
}
