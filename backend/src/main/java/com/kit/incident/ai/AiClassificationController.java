package com.kit.incident.ai;

import com.kit.incident.ai.dto.AiHealthResponse;
import com.kit.incident.ai.dto.AiSuggestionResponse;
import com.kit.incident.ai.dto.ReviewAiSuggestionRequest;
import com.kit.incident.security.CustomUserDetails;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AiClassificationController {

    private final AiClassificationService aiClassificationService;

    public AiClassificationController(AiClassificationService aiClassificationService) {
        this.aiClassificationService = aiClassificationService;
    }

    @GetMapping("/ai/health")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN', 'MANAGEMENT')")
    public AiHealthResponse health() {
        return aiClassificationService.checkHealth();
    }

    @GetMapping("/incidents/{id}/ai/suggestions")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public List<AiSuggestionResponse> listSuggestions(@PathVariable UUID id) {
        return aiClassificationService.listSuggestions(id);
    }

    @PostMapping("/incidents/{id}/ai/classify")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public AiSuggestionResponse classifyNow(@PathVariable UUID id) {
        return aiClassificationService.classifyIncident(id);
    }

    @PostMapping("/incidents/{id}/ai/suggestions/{suggestionId}/review")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public AiSuggestionResponse reviewSuggestion(@PathVariable UUID id,
                                                 @PathVariable UUID suggestionId,
                                                 @Valid @RequestBody ReviewAiSuggestionRequest request,
                                                 @AuthenticationPrincipal CustomUserDetails principal) {
        return aiClassificationService.reviewSuggestion(id, suggestionId, request.accept(), principal);
    }
}
