package com.kit.incident.ai.dto;

import java.util.List;
import java.util.UUID;

public record ResolutionAssistResponse(
        UUID suggestionId,
        UUID incidentId,
        boolean aiAvailable,
        boolean insufficientContext,
        String message,
        String modelName,
        List<ProbableCauseDto> probableCauses,
        List<RecommendedStepDto> recommendedSteps,
        List<String> verificationChecks,
        List<String> riskNotes,
        List<RagCitationDto> citations
) {
    public record ProbableCauseDto(
            String cause,
            String likelihood,
            List<String> evidenceSourceIds
    ) {
    }

    public record RecommendedStepDto(
            String step,
            List<String> sourceIds
    ) {
    }
}
