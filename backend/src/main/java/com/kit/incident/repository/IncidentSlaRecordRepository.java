package com.kit.incident.repository;

import com.kit.incident.domain.entity.IncidentSlaRecord;
import com.kit.incident.domain.enums.SlaStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentSlaRecordRepository extends JpaRepository<IncidentSlaRecord, UUID> {
    Optional<IncidentSlaRecord> findByIncidentId(UUID incidentId);
    List<IncidentSlaRecord> findByStatusIn(Collection<SlaStatus> statuses);
}
