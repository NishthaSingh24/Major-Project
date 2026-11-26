package com.kit.incident.sla;

import com.kit.incident.incident.IncidentService;
import com.kit.incident.security.CustomUserDetails;
import com.kit.incident.sla.dto.IncidentSlaResponse;
import com.kit.incident.sla.dto.SlaPolicyResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class SlaController {

    private final SlaService slaService;
    private final IncidentService incidentService;

    public SlaController(SlaService slaService, IncidentService incidentService) {
        this.slaService = slaService;
        this.incidentService = incidentService;
    }

    @GetMapping("/sla/policies")
    public List<SlaPolicyResponse> listPolicies() {
        return slaService.listPolicies();
    }

    @GetMapping("/incidents/{id}/sla")
    public IncidentSlaResponse getIncidentSla(@PathVariable UUID id,
                                              @AuthenticationPrincipal CustomUserDetails principal) {
        incidentService.getIncident(id, principal);
        return slaService.getForIncident(id);
    }
}
