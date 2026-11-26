package com.kit.incident.incident;

import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.incident.dto.*;
import com.kit.incident.security.CustomUserDetails;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request,
                                   @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.createIncident(request, principal);
    }

    @GetMapping
    public PageResponse<IncidentResponse> list(
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentPriority priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.listIncidents(principal, status, priority, category, search, pageable);
    }

    @GetMapping("/{id}")
    public IncidentResponse get(@PathVariable UUID id,
                                @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.getIncident(id, principal);
    }

    @PatchMapping("/{id}")
    public IncidentResponse update(@PathVariable UUID id,
                                   @Valid @RequestBody UpdateIncidentRequest request,
                                   @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.updateIncident(id, request, principal);
    }

    @PostMapping("/{id}/assign")
    public IncidentResponse assign(@PathVariable UUID id,
                                   @Valid @RequestBody AssignIncidentRequest request,
                                   @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.assignIncident(id, request, principal);
    }

    @PostMapping("/{id}/status")
    public IncidentResponse transitionStatus(@PathVariable UUID id,
                                             @Valid @RequestBody TransitionStatusRequest request,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.transitionStatus(id, request, principal);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentCommentResponse addComment(@PathVariable UUID id,
                                              @Valid @RequestBody CreateCommentRequest request,
                                              @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.addComment(id, request, principal);
    }

    @GetMapping("/{id}/comments")
    public List<IncidentCommentResponse> listComments(@PathVariable UUID id,
                                                      @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.listComments(id, principal);
    }

    @GetMapping("/{id}/history")
    public PageResponse<AuditLogResponse> history(
            @PathVariable UUID id,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.getHistory(id, principal, pageable);
    }

    @PostMapping("/{id}/resolution-review")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public IncidentResponse reviewResolution(@PathVariable UUID id,
                                             @Valid @RequestBody ReviewResolutionRequest request,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        return incidentService.reviewResolution(id, request, principal);
    }
}
