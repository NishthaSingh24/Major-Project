package com.kit.incident.sla.dto;

import com.kit.incident.domain.entity.SlaPolicy;
import com.kit.incident.domain.enums.IncidentPriority;
import java.util.UUID;

public record SlaPolicyResponse(
        UUID id,
        IncidentPriority priority,
        int responseMinutes,
        int resolutionMinutes
) {
    public static SlaPolicyResponse from(SlaPolicy policy) {
        return new SlaPolicyResponse(
                policy.getId(),
                policy.getPriority(),
                policy.getResponseMinutes(),
                policy.getResolutionMinutes()
        );
    }
}
