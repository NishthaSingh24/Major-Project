package com.kit.incident.ai.dto;

import java.util.List;

public record SimilarSearchResponse(
        String query,
        boolean aiAvailable,
        String message,
        List<SimilarIncidentResponse> results
) {
}
