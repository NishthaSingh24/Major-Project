package com.kit.incident.repository;

import com.kit.incident.domain.entity.SlaPolicy;
import com.kit.incident.domain.enums.IncidentPriority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, UUID> {
    Optional<SlaPolicy> findByPriority(IncidentPriority priority);
}
