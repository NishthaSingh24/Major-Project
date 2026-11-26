package com.kit.incident.incident;

import com.kit.incident.ai.IncidentCreatedEvent;
import com.kit.incident.domain.entity.*;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.incident.dto.*;
import com.kit.incident.knowledge.KnowledgeService;
import com.kit.incident.repository.*;
import com.kit.incident.security.CustomUserDetails;
import com.kit.incident.sla.SlaService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

@Service
public class IncidentService {

    private static final String ENTITY_INCIDENT = "INCIDENT";

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final IncidentAssignmentRepository assignmentRepository;
    private final IncidentCommentRepository commentRepository;
    private final AuditLogRepository auditLogRepository;
    private final IncidentStateMachine stateMachine;
    private final AuditService auditService;
    private final SlaService slaService;
    private final KnowledgeService knowledgeService;
    private final ApplicationEventPublisher eventPublisher;

    public IncidentService(IncidentRepository incidentRepository,
                           UserRepository userRepository,
                           TeamRepository teamRepository,
                           IncidentAssignmentRepository assignmentRepository,
                           IncidentCommentRepository commentRepository,
                           AuditLogRepository auditLogRepository,
                           IncidentStateMachine stateMachine,
                           AuditService auditService,
                           SlaService slaService,
                           KnowledgeService knowledgeService,
                           ApplicationEventPublisher eventPublisher) {
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.assignmentRepository = assignmentRepository;
        this.commentRepository = commentRepository;
        this.auditLogRepository = auditLogRepository;
        this.stateMachine = stateMachine;
        this.auditService = auditService;
        this.slaService = slaService;
        this.knowledgeService = knowledgeService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public IncidentResponse createIncident(CreateIncidentRequest request, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        if (actor.getRole() == Role.MANAGEMENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Management role is read-only");
        }

        Incident incident = new Incident();
        incident.setReferenceCode("INC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        incident.setTitle(request.title().trim());
        incident.setDescription(request.description().trim());
        incident.setAffectedService(trimOrNull(request.affectedService()));
        incident.setCategory(trimOrNull(request.category()));
        incident.setImpactDetails(trimOrNull(request.impactDetails()));
        incident.setStatus(IncidentStatus.NEW);
        incident.setPriority(request.priority() != null ? request.priority() : IncidentPriority.P3);
        incident.setSeverity(request.severity() != null ? request.severity() : IncidentSeverity.MEDIUM);
        incident.setReporter(actor);

        incident = incidentRepository.save(incident);
        slaService.createSlaRecord(incident);
        eventPublisher.publishEvent(new IncidentCreatedEvent(incident.getId()));

        auditService.record(actor, ENTITY_INCIDENT, incident.getId(), "INCIDENT_CREATED", Map.of(
                "referenceCode", incident.getReferenceCode(),
                "status", incident.getStatus().name(),
                "priority", incident.getPriority().name()
        ));

        return IncidentResponse.from(incident);
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> listIncidents(CustomUserDetails principal,
                                                        IncidentStatus status,
                                                        IncidentPriority priority,
                                                        String category,
                                                        String search,
                                                        Pageable pageable) {
        User actor = loadUser(principal.getId());

        Specification<Incident> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (actor.getRole() == Role.EMPLOYEE) {
                predicates.add(cb.equal(root.get("reporter").get("id"), actor.getId()));
            } else if (actor.getRole() == Role.SUPPORT_AGENT) {
                Predicate assignedToMe = cb.equal(root.get("assignedAgent").get("id"), actor.getId());
                if (actor.getTeam() != null) {
                    Predicate assignedToMyTeam = cb.equal(root.get("assignedTeam").get("id"), actor.getTeam().getId());
                    predicates.add(cb.or(assignedToMe, assignedToMyTeam));
                } else {
                    predicates.add(assignedToMe);
                }
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (category != null && !category.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase()));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern),
                        cb.like(cb.lower(root.get("referenceCode")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<IncidentResponse> page = incidentRepository.findAll(spec, pageable).map(IncidentResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public IncidentResponse getIncident(UUID id, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        Incident incident = loadIncident(id);
        requireCanView(actor, incident);
        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse updateIncident(UUID id, UpdateIncidentRequest request, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        if (actor.getRole() == Role.MANAGEMENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Management role is read-only");
        }

        Incident incident = loadIncident(id);
        requireCanView(actor, incident);

        if (actor.getRole() == Role.EMPLOYEE) {
            if (incident.getStatus() != IncidentStatus.NEW && incident.getStatus() != IncidentStatus.ASSIGNED) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Employees can only edit incidents in NEW or ASSIGNED status");
            }
            if (request.priority() != null || request.severity() != null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Employees cannot change incident priority or severity");
            }
        }

        if (request.title() != null) incident.setTitle(request.title().trim());
        if (request.description() != null) incident.setDescription(request.description().trim());
        if (request.affectedService() != null) incident.setAffectedService(trimOrNull(request.affectedService()));
        if (request.category() != null) incident.setCategory(trimOrNull(request.category()));
        if (request.impactDetails() != null) incident.setImpactDetails(trimOrNull(request.impactDetails()));
        if (request.priority() != null) incident.setPriority(request.priority());
        if (request.severity() != null) incident.setSeverity(request.severity());

        incident = incidentRepository.save(incident);
        if (request.priority() != null) {
            slaService.updatePriority(incident);
        }
        auditService.record(actor, ENTITY_INCIDENT, incident.getId(), "INCIDENT_UPDATED", Map.of(
                "priority", incident.getPriority().name(),
                "severity", incident.getSeverity().name()
        ));

        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse assignIncident(UUID id, AssignIncidentRequest request, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPPORT_AGENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only support agents or admins can assign incidents");
        }
        if (request.agentId() == null && request.teamId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Either agentId or teamId must be provided");
        }

        Incident incident = loadIncident(id);
        if (actor.getRole() == Role.SUPPORT_AGENT) {
            requireCanView(actor, incident);
        }

        User agent = null;
        if (request.agentId() != null) {
            agent = loadUser(request.agentId());
            if (agent.getRole() != Role.SUPPORT_AGENT && agent.getRole() != Role.ADMIN) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignee must be a SUPPORT_AGENT or ADMIN");
            }
        }

        Team team = null;
        if (request.teamId() != null) {
            team = teamRepository.findById(request.teamId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        }

        incident.setAssignedAgent(agent);
        incident.setAssignedTeam(team);
        if (incident.getStatus() == IncidentStatus.NEW) {
            incident.setStatus(IncidentStatus.ASSIGNED);
        }
        incident = incidentRepository.save(incident);
        slaService.recordFirstResponse(incident);

        IncidentAssignment assignment = new IncidentAssignment();
        assignment.setIncident(incident);
        assignment.setAssignedAgent(agent);
        assignment.setAssignedTeam(team);
        assignment.setAssignedBy(actor);
        assignment.setReason(trimOrNull(request.reason()));
        assignmentRepository.save(assignment);

        Map<String, Object> details = new LinkedHashMap<>();
        if (agent != null) details.put("assignedAgentEmail", agent.getEmail());
        if (team != null) details.put("assignedTeamName", team.getName());
        details.put("status", incident.getStatus().name());
        auditService.record(actor, ENTITY_INCIDENT, incident.getId(), "INCIDENT_ASSIGNED", details);

        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse transitionStatus(UUID id, TransitionStatusRequest request, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPPORT_AGENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only support agents or admins can change incident status");
        }

        Incident incident = loadIncident(id);
        requireCanView(actor, incident);

        IncidentStatus previous = incident.getStatus();
        IncidentStatus target = request.status();
        stateMachine.validateTransition(previous, target);

        incident.setStatus(target);
        if (target == IncidentStatus.RESOLVED) {
            incident.setResolvedAt(Instant.now());
            if (request.resolutionNotes() != null && !request.resolutionNotes().isBlank()) {
                incident.setResolutionNotes(request.resolutionNotes().trim());
            }
            if (incident.getResolutionApprovalStatus() == null) {
                incident.setResolutionApprovalStatus("PENDING");
            }
        } else if (target == IncidentStatus.CLOSED) {
            incident.setClosedAt(Instant.now());
        } else if (previous == IncidentStatus.RESOLVED && target == IncidentStatus.IN_PROGRESS) {
            incident.setClosedAt(null);
        }

        incident = incidentRepository.save(incident);
        if (target == IncidentStatus.IN_PROGRESS) {
            slaService.recordFirstResponse(incident);
        } else if (target == IncidentStatus.RESOLVED) {
            slaService.recordResolution(incident);
        }
        auditService.record(actor, ENTITY_INCIDENT, incident.getId(), "INCIDENT_STATUS_CHANGED", Map.of(
                "fromStatus", previous.name(),
                "toStatus", target.name()
        ));

        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentCommentResponse addComment(UUID id, CreateCommentRequest request, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        if (actor.getRole() == Role.MANAGEMENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Management role is read-only");
        }

        Incident incident = loadIncident(id);
        requireCanView(actor, incident);

        boolean internal = (actor.getRole() == Role.SUPPORT_AGENT || actor.getRole() == Role.ADMIN) && request.internal();

        IncidentComment comment = new IncidentComment();
        comment.setIncident(incident);
        comment.setAuthor(actor);
        comment.setBody(request.body().trim());
        comment.setInternal(internal);
        comment = commentRepository.save(comment);
        if (actor.getRole() == Role.SUPPORT_AGENT || actor.getRole() == Role.ADMIN) {
            slaService.recordFirstResponse(incident);
        }

        auditService.record(actor, ENTITY_INCIDENT, incident.getId(), "COMMENT_ADDED", Map.of(
                "commentId", comment.getId().toString(),
                "internal", internal
        ));

        return IncidentCommentResponse.from(comment);
    }

    @Transactional(readOnly = true)
    public List<IncidentCommentResponse> listComments(UUID id, CustomUserDetails principal) {
        User actor = loadUser(principal.getId());
        Incident incident = loadIncident(id);
        requireCanView(actor, incident);

        boolean canSeeInternal = actor.getRole() == Role.SUPPORT_AGENT || actor.getRole() == Role.ADMIN;
        return commentRepository.findByIncidentIdOrderByCreatedAtAsc(incident.getId()).stream()
                .filter(c -> canSeeInternal || !c.isInternal())
                .map(IncidentCommentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getHistory(UUID id, CustomUserDetails principal, Pageable pageable) {
        User actor = loadUser(principal.getId());
        Incident incident = loadIncident(id);
        requireCanView(actor, incident);

        Page<AuditLogResponse> page = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(ENTITY_INCIDENT, incident.getId(), pageable)
                .map(AuditLogResponse::from);
        return PageResponse.from(page);
    }

    @Transactional
    public IncidentResponse reviewResolution(UUID id, ReviewResolutionRequest request, CustomUserDetails principal) {
        User reviewer = loadUser(principal.getId());
        if (reviewer.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can approve or reject resolutions for knowledge reuse");
        }

        Incident incident = loadIncident(id);
        if (incident.getStatus() != IncidentStatus.RESOLVED && incident.getStatus() != IncidentStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incident must be RESOLVED or CLOSED before resolution review");
        }
        if (incident.getResolutionNotes() == null || incident.getResolutionNotes().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incident must have resolution notes before review");
        }

        boolean approved = Boolean.TRUE.equals(request.approved());
        incident.setResolutionApprovalStatus(approved ? "APPROVED" : "REJECTED");
        incident.setResolutionReviewedBy(reviewer);
        incident.setResolutionReviewedAt(Instant.now());
        incident.setResolutionReviewNotes(trimOrNull(request.reviewNotes()));
        incident = incidentRepository.save(incident);

        if (approved) {
            knowledgeService.indexApprovedResolution(incident, reviewer);
        } else {
            knowledgeService.removeResolvedIncidentKnowledge(incident.getId());
        }

        auditService.record(reviewer, ENTITY_INCIDENT, incident.getId(),
                approved ? "RESOLUTION_APPROVED_FOR_KNOWLEDGE" : "RESOLUTION_REJECTED_FOR_KNOWLEDGE",
                Map.of(
                        "decision", incident.getResolutionApprovalStatus(),
                        "reviewedBy", reviewer.getEmail(),
                        "notes", incident.getResolutionReviewNotes() != null ? incident.getResolutionReviewNotes() : ""
                ));

        return IncidentResponse.from(incident);
    }

    private void requireCanView(User actor, Incident incident) {
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.MANAGEMENT) {
            return;
        }
        if (actor.getRole() == Role.EMPLOYEE) {
            if (!incident.getReporter().getId().equals(actor.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own incidents");
            }
            return;
        }
        if (actor.getRole() == Role.SUPPORT_AGENT) {
            boolean assignedToMe = incident.getAssignedAgent() != null
                    && incident.getAssignedAgent().getId().equals(actor.getId());
            boolean assignedToMyTeam = actor.getTeam() != null
                    && incident.getAssignedTeam() != null
                    && incident.getAssignedTeam().getId().equals(actor.getTeam().getId());
            if (!assignedToMe && !assignedToMyTeam) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Incident is outside your assigned scope");
            }
        }
    }

    private User loadUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private Incident loadIncident(UUID id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
