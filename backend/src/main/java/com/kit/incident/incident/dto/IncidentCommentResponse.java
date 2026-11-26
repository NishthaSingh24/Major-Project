package com.kit.incident.incident.dto;

import com.kit.incident.domain.entity.IncidentComment;
import java.time.Instant;
import java.util.UUID;

public record IncidentCommentResponse(
        UUID id,
        UUID incidentId,
        UUID authorId,
        String authorName,
        String body,
        boolean internal,
        Instant createdAt
) {
    public static IncidentCommentResponse from(IncidentComment comment) {
        return new IncidentCommentResponse(
                comment.getId(),
                comment.getIncident().getId(),
                comment.getAuthor().getId(),
                comment.getAuthor().getFullName(),
                comment.getBody(),
                comment.isInternal(),
                comment.getCreatedAt()
        );
    }
}
