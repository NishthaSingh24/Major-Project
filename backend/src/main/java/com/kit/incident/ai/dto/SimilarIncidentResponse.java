package com.kit.incident.ai.dto;

import java.util.UUID;

public record SimilarIncidentResponse(
        UUID incidentId,
        String referenceCode,
        String title,
        String status,
        String priority,
        double similarityScore,
        String matchReason
) {
}
