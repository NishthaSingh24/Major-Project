package com.kit.incident.ai.dto;

import jakarta.validation.constraints.NotNull;

public record SuggestionFeedbackRequest(
        @NotNull(message = "helpful is required")
        Boolean helpful
) {
}
