package com.kit.incident.ai.dto;

import jakarta.validation.constraints.NotNull;

public record ReviewAiSuggestionRequest(
        @NotNull(message = "accept is required")
        Boolean accept
) {
}
