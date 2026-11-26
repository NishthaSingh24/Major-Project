package com.kit.incident.ai.dto;

import com.kit.incident.domain.entity.AiSuggestion;
import com.kit.incident.domain.enums.AiSuggestionStatus;
import com.kit.incident.domain.enums.AiSuggestionType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AiSuggestionResponse(
        UUID id,
        UUID incidentId,
        AiSuggestionType suggestionType,
        String modelName,
        Map<String, Object> payload,
        AiSuggestionStatus status,
        Integer latencyMs,
        UUID reviewedById,
        Instant reviewedAt,
        Boolean helpful,
        Instant createdAt
) {
    public static AiSuggestionResponse from(AiSuggestion s) {
        return new AiSuggestionResponse(
                s.getId(),
                s.getIncident().getId(),
                s.getSuggestionType(),
                s.getModelName(),
                s.getPayload(),
                s.getStatus(),
                s.getLatencyMs(),
                s.getReviewedBy() != null ? s.getReviewedBy().getId() : null,
                s.getReviewedAt(),
                s.getHelpful(),
                s.getCreatedAt()
        );
    }
}
