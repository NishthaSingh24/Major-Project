package com.kit.incident.incident;

import com.kit.incident.domain.enums.IncidentStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Set;

/**
 * Enforces explicit incident lifecycle transitions.
 */
@Component
public class IncidentStateMachine {

    private static final Map<IncidentStatus, Set<IncidentStatus>> ALLOWED_TRANSITIONS = Map.of(
            IncidentStatus.NEW, Set.of(IncidentStatus.ASSIGNED),
            IncidentStatus.ASSIGNED, Set.of(IncidentStatus.IN_PROGRESS, IncidentStatus.ESCALATED),
            IncidentStatus.IN_PROGRESS, Set.of(IncidentStatus.RESOLVED, IncidentStatus.ESCALATED),
            IncidentStatus.ESCALATED, Set.of(IncidentStatus.IN_PROGRESS, IncidentStatus.RESOLVED),
            IncidentStatus.RESOLVED, Set.of(IncidentStatus.CLOSED, IncidentStatus.IN_PROGRESS),
            IncidentStatus.CLOSED, Set.of()
    );

    public void validateTransition(IncidentStatus current, IncidentStatus target) {
        if (current == target) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Incident is already in status " + current);
        }
        Set<IncidentStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid status transition from " + current + " to " + target);
        }
    }
}
