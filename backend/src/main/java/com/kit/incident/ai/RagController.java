package com.kit.incident.ai;

import com.kit.incident.ai.dto.ResolutionAssistResponse;
import com.kit.incident.ai.dto.SuggestionFeedbackRequest;
import com.kit.incident.security.CustomUserDetails;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/incidents/{id}/ai")
public class RagController {

    private final RagResolutionService ragResolutionService;

    public RagController(RagResolutionService ragResolutionService) {
        this.ragResolutionService = ragResolutionService;
    }

    @PostMapping("/resolution-assist")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public ResolutionAssistResponse resolutionAssist(@PathVariable UUID id,
                                                     @AuthenticationPrincipal CustomUserDetails principal) {
        return ragResolutionService.assist(id, principal);
    }

    @PostMapping("/suggestions/{suggestionId}/feedback")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public Map<String, Object> feedback(@PathVariable UUID id,
                                        @PathVariable UUID suggestionId,
                                        @Valid @RequestBody SuggestionFeedbackRequest request,
                                        @AuthenticationPrincipal CustomUserDetails principal) {
        ragResolutionService.recordFeedback(id, suggestionId, request.helpful(), principal);
        return Map.of("suggestionId", suggestionId, "helpful", request.helpful());
    }
}
