package com.kit.incident.incident.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewResolutionRequest(
        @NotNull(message = "approved is required")
        Boolean approved,

        @Size(max = 2000, message = "Review notes must be at most 2000 characters")
        String reviewNotes
) {
}
