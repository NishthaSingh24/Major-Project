package com.kit.incident.repository;

import com.kit.incident.domain.entity.AiSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AiSuggestionRepository extends JpaRepository<AiSuggestion, UUID> {
    List<AiSuggestion> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId);
}
