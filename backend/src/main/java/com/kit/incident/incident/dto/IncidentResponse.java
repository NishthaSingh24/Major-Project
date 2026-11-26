package com.kit.incident.incident.dto;

import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import java.time.Instant;
import java.util.UUID;

public record IncidentResponse(
        UUID id,
        String referenceCode,
        String title,
        String description,
        String affectedService,
        String category,
        String impactDetails,
        IncidentStatus status,
        IncidentPriority priority,
        IncidentSeverity severity,
        UUID reporterId,
        String reporterName,
        UUID assignedAgentId,
        String assignedAgentName,
        UUID assignedTeamId,
        String assignedTeamName,
        String resolutionNotes,
        String resolutionApprovalStatus,
        Instant resolutionReviewedAt,
        String resolutionReviewNotes,
        Instant resolvedAt,
        Instant closedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getReferenceCode(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getAffectedService(),
                incident.getCategory(),
                incident.getImpactDetails(),
                incident.getStatus(),
                incident.getPriority(),
                incident.getSeverity(),
                incident.getReporter().getId(),
                incident.getReporter().getFullName(),
                incident.getAssignedAgent() != null ? incident.getAssignedAgent().getId() : null,
                incident.getAssignedAgent() != null ? incident.getAssignedAgent().getFullName() : null,
                incident.getAssignedTeam() != null ? incident.getAssignedTeam().getId() : null,
                incident.getAssignedTeam() != null ? incident.getAssignedTeam().getName() : null,
                incident.getResolutionNotes(),
                incident.getResolutionApprovalStatus(),
                incident.getResolutionReviewedAt(),
                incident.getResolutionReviewNotes(),
                incident.getResolvedAt(),
                incident.getClosedAt(),
                incident.getCreatedAt(),
                incident.getUpdatedAt()
        );
    }
}
