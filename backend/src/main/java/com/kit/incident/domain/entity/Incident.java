package com.kit.incident.domain.entity;

import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "reference_code", nullable = false, unique = true, length = 32)
    private String referenceCode;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "affected_service", length = 150)
    private String affectedService;

    @Column(length = 100)
    private String category;

    @Column(name = "impact_details", columnDefinition = "TEXT")
    private String impactDetails;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IncidentStatus status = IncidentStatus.NEW;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IncidentPriority priority = IncidentPriority.P3;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentSeverity severity = IncidentSeverity.MEDIUM;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_agent_id")
    private User assignedAgent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_team_id")
    private Team assignedTeam;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolution_approval_status", length = 20)
    private String resolutionApprovalStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolution_reviewed_by_id")
    private User resolutionReviewedBy;

    @Column(name = "resolution_reviewed_at")
    private Instant resolutionReviewedAt;

    @Column(name = "resolution_review_notes", columnDefinition = "TEXT")
    private String resolutionReviewNotes;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAffectedService() { return affectedService; }
    public void setAffectedService(String affectedService) { this.affectedService = affectedService; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getImpactDetails() { return impactDetails; }
    public void setImpactDetails(String impactDetails) { this.impactDetails = impactDetails; }
    public IncidentStatus getStatus() { return status; }
    public void setStatus(IncidentStatus status) { this.status = status; }
    public IncidentPriority getPriority() { return priority; }
    public void setPriority(IncidentPriority priority) { this.priority = priority; }
    public IncidentSeverity getSeverity() { return severity; }
    public void setSeverity(IncidentSeverity severity) { this.severity = severity; }
    public User getReporter() { return reporter; }
    public void setReporter(User reporter) { this.reporter = reporter; }
    public User getAssignedAgent() { return assignedAgent; }
    public void setAssignedAgent(User assignedAgent) { this.assignedAgent = assignedAgent; }
    public Team getAssignedTeam() { return assignedTeam; }
    public void setAssignedTeam(Team assignedTeam) { this.assignedTeam = assignedTeam; }
    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
    public String getResolutionApprovalStatus() { return resolutionApprovalStatus; }
    public void setResolutionApprovalStatus(String resolutionApprovalStatus) { this.resolutionApprovalStatus = resolutionApprovalStatus; }
    public User getResolutionReviewedBy() { return resolutionReviewedBy; }
    public void setResolutionReviewedBy(User resolutionReviewedBy) { this.resolutionReviewedBy = resolutionReviewedBy; }
    public Instant getResolutionReviewedAt() { return resolutionReviewedAt; }
    public void setResolutionReviewedAt(Instant resolutionReviewedAt) { this.resolutionReviewedAt = resolutionReviewedAt; }
    public String getResolutionReviewNotes() { return resolutionReviewNotes; }
    public void setResolutionReviewNotes(String resolutionReviewNotes) { this.resolutionReviewNotes = resolutionReviewNotes; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
