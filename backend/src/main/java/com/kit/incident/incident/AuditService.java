package com.kit.incident.incident;

import com.kit.incident.domain.entity.AuditLog;
import com.kit.incident.domain.entity.User;
import com.kit.incident.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(User actor, String entityType, UUID entityId, String action, Map<String, Object> details) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setAction(action);
        log.setDetails(details);
        auditLogRepository.save(log);
    }
}
