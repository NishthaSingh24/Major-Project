package com.kit.incident.repository;

import com.kit.incident.domain.entity.IncidentAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IncidentAssignmentRepository extends JpaRepository<IncidentAssignment, UUID> {
    List<IncidentAssignment> findByIncidentIdOrderByAssignedAtDesc(UUID incidentId);
}
