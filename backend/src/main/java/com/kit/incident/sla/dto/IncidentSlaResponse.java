package com.kit.incident.sla.dto;

import com.kit.incident.domain.entity.IncidentSlaRecord;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.SlaStatus;
import java.time.Instant;
import java.util.UUID;

public record IncidentSlaResponse(
        UUID id,
        UUID incidentId,
        IncidentPriority priority,
        Instant responseDueAt,
        Instant resolutionDueAt,
        Instant firstRespondedAt,
        Instant resolvedAt,
        SlaStatus status,
        boolean escalated,
        Instant escalatedAt
) {
    public static IncidentSlaResponse from(IncidentSlaRecord record) {
        return new IncidentSlaResponse(
                record.getId(),
                record.getIncident().getId(),
                record.getSlaPolicy().getPriority(),
                record.getResponseDueAt(),
                record.getResolutionDueAt(),
                record.getFirstRespondedAt(),
                record.getResolvedAt(),
                record.getStatus(),
                record.isEscalated(),
                record.getEscalatedAt()
        );
    }
}
