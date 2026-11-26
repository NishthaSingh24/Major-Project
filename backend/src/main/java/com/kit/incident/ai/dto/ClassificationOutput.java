package com.kit.incident.ai.dto;

import com.kit.incident.ai.IncidentCategory;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;

public record ClassificationOutput(
        IncidentCategory category,
        IncidentSeverity severity,
        IncidentPriority priority,
        String affectedService,
        String suggestedDepartment,
        double confidence,
        String shortSummary,
        String rationale
) {
}
