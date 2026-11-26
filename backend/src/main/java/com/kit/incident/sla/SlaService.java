package com.kit.incident.sla;

import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.IncidentSlaRecord;
import com.kit.incident.domain.entity.SlaPolicy;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.domain.enums.SlaStatus;
import com.kit.incident.incident.AuditService;
import com.kit.incident.notification.NotificationService;
import com.kit.incident.repository.IncidentRepository;
import com.kit.incident.repository.IncidentSlaRecordRepository;
import com.kit.incident.repository.SlaPolicyRepository;
import com.kit.incident.sla.dto.IncidentSlaResponse;
import com.kit.incident.sla.dto.SlaCheckResultDto;
import com.kit.incident.sla.dto.SlaPolicyResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SlaService {

    private final SlaPolicyRepository slaPolicyRepository;
    private final IncidentSlaRecordRepository slaRecordRepository;
    private final IncidentRepository incidentRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final Clock clock;
    private final double atRiskRatio;

    public SlaService(SlaPolicyRepository slaPolicyRepository,
                      IncidentSlaRecordRepository slaRecordRepository,
                      IncidentRepository incidentRepository,
                      NotificationService notificationService,
                      AuditService auditService,
                      Clock clock,
                      @Value("${app.sla.at-risk-ratio:0.25}") double atRiskRatio) {
        this.slaPolicyRepository = slaPolicyRepository;
        this.slaRecordRepository = slaRecordRepository;
        this.incidentRepository = incidentRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.clock = clock;
        this.atRiskRatio = atRiskRatio;
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> listPolicies() {
        return slaPolicyRepository.findAll().stream()
                .map(SlaPolicyResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentSlaResponse getForIncident(UUID incidentId) {
        IncidentSlaRecord record = slaRecordRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SLA record not found"));
        return IncidentSlaResponse.from(record);
    }

    @Transactional
    public void createSlaRecord(Incident incident) {
        if (slaRecordRepository.findByIncidentId(incident.getId()).isPresent()) {
            return;
        }
        SlaPolicy policy = slaPolicyRepository.findByPriority(incident.getPriority())
                .orElseThrow(() -> new IllegalStateException("Missing SLA policy for priority " + incident.getPriority()));

        Instant baseTime = incident.getCreatedAt() != null ? incident.getCreatedAt() : Instant.now(clock);
        IncidentSlaRecord record = new IncidentSlaRecord();
        record.setIncident(incident);
        record.setSlaPolicy(policy);
        record.setResponseDueAt(baseTime.plus(policy.getResponseMinutes(), ChronoUnit.MINUTES));
        record.setResolutionDueAt(baseTime.plus(policy.getResolutionMinutes(), ChronoUnit.MINUTES));
        record.setStatus(SlaStatus.ON_TRACK);
        slaRecordRepository.save(record);

        auditService.record(incident.getReporter(), "INCIDENT", incident.getId(), "SLA_CREATED", Map.of(
                "priority", policy.getPriority().name(),
                "responseDueAt", record.getResponseDueAt().toString(),
                "resolutionDueAt", record.getResolutionDueAt().toString()
        ));
    }

    @Transactional
    public void updatePriority(Incident incident) {
        slaRecordRepository.findByIncidentId(incident.getId()).ifPresent(record -> {
            if (record.getStatus() == SlaStatus.MET || record.getStatus() == SlaStatus.BREACHED) {
                return;
            }
            SlaPolicy policy = slaPolicyRepository.findByPriority(incident.getPriority())
                    .orElseThrow(() -> new IllegalStateException("Missing SLA policy for priority " + incident.getPriority()));
            Instant baseTime = incident.getCreatedAt() != null ? incident.getCreatedAt() : Instant.now(clock);
            record.setSlaPolicy(policy);
            record.setResponseDueAt(baseTime.plus(policy.getResponseMinutes(), ChronoUnit.MINUTES));
            record.setResolutionDueAt(baseTime.plus(policy.getResolutionMinutes(), ChronoUnit.MINUTES));
            slaRecordRepository.save(record);
        });
    }

    @Transactional
    public void recordFirstResponse(Incident incident) {
        slaRecordRepository.findByIncidentId(incident.getId()).ifPresent(record -> {
            if (record.getFirstRespondedAt() == null) {
                record.setFirstRespondedAt(Instant.now(clock));
                slaRecordRepository.save(record);
            }
        });
    }

    @Transactional
    public void recordResolution(Incident incident) {
        slaRecordRepository.findByIncidentId(incident.getId()).ifPresent(record -> {
            Instant now = Instant.now(clock);
            if (record.getFirstRespondedAt() == null) {
                record.setFirstRespondedAt(now);
            }
            record.setResolvedAt(now);
            record.setStatus(now.isAfter(record.getResolutionDueAt()) ? SlaStatus.BREACHED : SlaStatus.MET);
            slaRecordRepository.save(record);
        });
    }

    @Transactional
    public SlaCheckResultDto evaluateOpenSlas() {
        return evaluateOpenSlasAt(Instant.now(clock));
    }

    @Transactional
    public SlaCheckResultDto evaluateOpenSlasAt(Instant now) {
        List<IncidentSlaRecord> openRecords = slaRecordRepository.findByStatusIn(
                List.of(SlaStatus.ON_TRACK, SlaStatus.AT_RISK));

        int markedAtRisk = 0;
        int markedBreached = 0;
        int escalatedCount = 0;

        for (IncidentSlaRecord record : openRecords) {
            Incident incident = record.getIncident();
            if (incident.getStatus() == IncidentStatus.RESOLVED || incident.getStatus() == IncidentStatus.CLOSED) {
                continue;
            }

            boolean responseBreached = record.getFirstRespondedAt() == null && now.isAfter(record.getResponseDueAt());
            boolean resolutionBreached = now.isAfter(record.getResolutionDueAt());

            if (responseBreached || resolutionBreached) {
                record.setStatus(SlaStatus.BREACHED);
                markedBreached++;

                if (!record.isEscalated()) {
                    record.setEscalated(true);
                    record.setEscalatedAt(now);
                    escalatedCount++;

                    if (incident.getStatus() != IncidentStatus.ESCALATED) {
                        incident.setStatus(IncidentStatus.ESCALATED);
                        incidentRepository.save(incident);
                    }

                    String reason = resolutionBreached ? "Resolution SLA breached" : "Response SLA breached";
                    auditService.record(null, "INCIDENT", incident.getId(), "SLA_ESCALATED", Map.of(
                            "reason", reason,
                            "escalatedAt", now.toString()
                    ));

                    String title = "SLA Escalation: " + incident.getReferenceCode();
                    String msg = reason + " for incident '" + incident.getTitle() + "' (" + incident.getPriority() + ").";
                    notificationService.notifyAdmins(incident, title, msg);
                    if (incident.getAssignedAgent() != null) {
                        notificationService.notifyUser(incident.getAssignedAgent(), incident, title, msg);
                    }
                }
                slaRecordRepository.save(record);
                continue;
            }

            if (record.getStatus() == SlaStatus.ON_TRACK && isAtRisk(incident, record, now)) {
                record.setStatus(SlaStatus.AT_RISK);
                slaRecordRepository.save(record);
                markedAtRisk++;

                auditService.record(null, "INCIDENT", incident.getId(), "SLA_AT_RISK", Map.of(
                        "evaluatedAt", now.toString(),
                        "resolutionDueAt", record.getResolutionDueAt().toString()
                ));

                String title = "SLA At Risk: " + incident.getReferenceCode();
                String msg = "Incident '" + incident.getTitle() + "' is approaching its SLA deadline.";
                if (incident.getAssignedAgent() != null) {
                    notificationService.notifyUser(incident.getAssignedAgent(), incident, title, msg);
                } else {
                    notificationService.notifyAdmins(incident, title, msg);
                }
            }
        }

        return new SlaCheckResultDto(now, openRecords.size(), markedAtRisk, markedBreached, escalatedCount);
    }

    private boolean isAtRisk(Incident incident, IncidentSlaRecord record, Instant now) {
        if (isWindowAtRisk(incident.getCreatedAt(), record.getResolutionDueAt(), now)) {
            return true;
        }
        return record.getFirstRespondedAt() == null
                && isWindowAtRisk(incident.getCreatedAt(), record.getResponseDueAt(), now);
    }

    private boolean isWindowAtRisk(Instant start, Instant due, Instant now) {
        long totalSeconds = Duration.between(start, due).getSeconds();
        if (totalSeconds <= 0) {
            return true;
        }
        long remainingSeconds = Duration.between(now, due).getSeconds();
        return remainingSeconds <= (long) Math.ceil(totalSeconds * atRiskRatio);
    }
}
