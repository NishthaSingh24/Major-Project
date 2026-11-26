package com.kit.incident.incident;

import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.Team;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.repository.IncidentRepository;
import com.kit.incident.repository.TeamRepository;
import com.kit.incident.repository.UserRepository;
import com.kit.incident.sla.SlaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Seeds synthetic demo incidents and teams in dev profile only.
 */
@Component
@Order(2)
@Profile("dev")
@ConditionalOnProperty(prefix = "app.dev-seed", name = "enabled", havingValue = "true")
public class DevIncidentSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevIncidentSeeder.class);

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final IncidentRepository incidentRepository;
    private final AuditService auditService;
    private final SlaService slaService;

    public DevIncidentSeeder(TeamRepository teamRepository,
                             UserRepository userRepository,
                             IncidentRepository incidentRepository,
                             AuditService auditService,
                             SlaService slaService) {
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.incidentRepository = incidentRepository;
        this.auditService = auditService;
        this.slaService = slaService;
    }

    @Override
    public void run(String... args) {
        Team platformTeam = teamRepository.findByName("Platform Engineering").orElseGet(() -> {
            Team t = new Team();
            t.setName("Platform Engineering");
            t.setDescription("[DEV-SYNTHETIC] Handles payment, API, and database incidents");
            return teamRepository.save(t);
        });

        User agent = userRepository.findByEmail("agent@incident.local").orElse(null);
        if (agent != null && agent.getTeam() == null) {
            agent.setTeam(platformTeam);
            userRepository.save(agent);
        }

        if (incidentRepository.count() > 0) {
            return;
        }

        User employee = userRepository.findByEmail("employee@incident.local").orElse(null);
        if (employee == null) {
            return;
        }

        createSeedIncident(
                "INC-DEMO-001",
                "[DEV-SYNTHETIC] Payment API returning HTTP 500 after release",
                "Customers see HTTP 500 errors during checkout immediately after the v2.4 deployment.",
                "payment-api",
                "APPLICATION",
                IncidentStatus.ASSIGNED,
                IncidentPriority.P1,
                IncidentSeverity.CRITICAL,
                employee,
                agent,
                platformTeam
        );

        createSeedIncident(
                "INC-DEMO-002",
                "[DEV-SYNTHETIC] Corporate VPN disconnects every 10 minutes",
                "Remote staff experience frequent VPN drops when connected to the EU gateway.",
                "vpn-gateway",
                "NETWORK",
                IncidentStatus.NEW,
                IncidentPriority.P2,
                IncidentSeverity.HIGH,
                employee,
                null,
                null
        );
    }

    private void createSeedIncident(String ref,
                                    String title,
                                    String description,
                                    String service,
                                    String category,
                                    IncidentStatus status,
                                    IncidentPriority priority,
                                    IncidentSeverity severity,
                                    User reporter,
                                    User agent,
                                    Team team) {
        Incident inc = new Incident();
        inc.setReferenceCode(ref);
        inc.setTitle(title);
        inc.setDescription(description);
        inc.setAffectedService(service);
        inc.setCategory(category);
        inc.setStatus(status);
        inc.setPriority(priority);
        inc.setSeverity(severity);
        inc.setReporter(reporter);
        inc.setAssignedAgent(agent);
        inc.setAssignedTeam(team);
        inc = incidentRepository.save(inc);
        slaService.createSlaRecord(inc);

        auditService.record(reporter, "INCIDENT", inc.getId(), "INCIDENT_SEEDED_DEV", Map.of(
                "referenceCode", ref,
                "synthetic", true
        ));
        log.info("Seeded dev incident {}", ref);
    }
}
