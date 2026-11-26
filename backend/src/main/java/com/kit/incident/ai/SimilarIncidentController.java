package com.kit.incident.ai;

import com.kit.incident.ai.dto.SimilarSearchResponse;
import com.kit.incident.incident.IncidentService;
import com.kit.incident.security.CustomUserDetails;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/incidents")
public class SimilarIncidentController {

    private final IncidentEmbeddingService embeddingService;
    private final IncidentService incidentService;

    public SimilarIncidentController(IncidentEmbeddingService embeddingService,
                                     IncidentService incidentService) {
        this.embeddingService = embeddingService;
        this.incidentService = incidentService;
    }

    @GetMapping("/similar")
    public SimilarSearchResponse searchSimilar(
            @RequestParam String query,
            @RequestParam(defaultValue = "${app.similarity.default-top-k:5}") int topK,
            @RequestParam(defaultValue = "${app.similarity.default-threshold:0.55}") double threshold,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return embeddingService.searchSimilarByQuery(query, topK, threshold, null, principal);
    }

    @GetMapping("/{id}/similar")
    public SimilarSearchResponse findSimilarForIncident(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "${app.similarity.default-top-k:5}") int topK,
            @RequestParam(defaultValue = "${app.similarity.default-threshold:0.55}") double threshold,
            @AuthenticationPrincipal CustomUserDetails principal) {
        incidentService.getIncident(id, principal);
        return embeddingService.findSimilarForIncident(id, topK, threshold, principal);
    }

    @PostMapping("/{id}/embed")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public Map<String, Object> embedIncident(@PathVariable UUID id,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        incidentService.getIncident(id, principal);
        boolean updated = embeddingService.embedIncidentIfNeeded(id);
        return Map.of("incidentId", id, "embedded", updated);
    }
}
