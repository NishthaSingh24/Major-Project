package com.kit.incident.ai.dto;

public record AiHealthResponse(
        boolean ollamaAvailable,
        String baseUrl,
        String chatModel,
        String message
) {
}
