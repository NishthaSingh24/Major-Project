package com.kit.incident.ai.dto;

import java.util.UUID;

public record RagCitationDto(
        UUID sourceId,
        String title,
        String type,
        String snippet,
        double similarityScore
) {
}
