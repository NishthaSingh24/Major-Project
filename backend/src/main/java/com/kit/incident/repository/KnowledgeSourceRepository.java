package com.kit.incident.repository;

import com.kit.incident.domain.entity.KnowledgeSource;
import com.kit.incident.domain.enums.KnowledgeSourceType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface KnowledgeSourceRepository extends JpaRepository<KnowledgeSource, UUID> {
    Optional<KnowledgeSource> findByIncidentIdAndSourceType(UUID incidentId, KnowledgeSourceType sourceType);
}
