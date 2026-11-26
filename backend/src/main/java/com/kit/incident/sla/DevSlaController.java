package com.kit.incident.sla;

import com.kit.incident.sla.dto.SlaCheckResultDto;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Dev-only SLA trigger endpoint for deterministic testing and demoing.
 */
@RestController
@Profile("dev")
@RequestMapping("/api/dev/sla")
public class DevSlaController {

    private final SlaService slaService;
    private final Clock clock;

    public DevSlaController(SlaService slaService, Clock clock) {
        this.slaService = slaService;
        this.clock = clock;
    }

    @PostMapping("/run-now")
    @PreAuthorize("hasRole('ADMIN')")
    public SlaCheckResultDto runNow(@RequestParam(defaultValue = "0") long offsetMinutes) {
        Instant evaluatedAt = Instant.now(clock).plus(offsetMinutes, ChronoUnit.MINUTES);
        return slaService.evaluateOpenSlasAt(evaluatedAt);
    }
}
