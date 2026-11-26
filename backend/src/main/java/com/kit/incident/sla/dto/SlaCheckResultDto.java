package com.kit.incident.sla.dto;

import java.time.Instant;

public record SlaCheckResultDto(
        Instant evaluatedAt,
        int evaluatedCount,
        int markedAtRisk,
        int markedBreached,
        int escalatedCount
) {
}
