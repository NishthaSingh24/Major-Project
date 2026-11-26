package com.kit.incident.ai;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AsyncClassificationListener {

    private final AiClassificationService aiClassificationService;
    private final IncidentEmbeddingService incidentEmbeddingService;

    public AsyncClassificationListener(AiClassificationService aiClassificationService,
                                       IncidentEmbeddingService incidentEmbeddingService) {
        this.aiClassificationService = aiClassificationService;
        this.incidentEmbeddingService = incidentEmbeddingService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onIncidentCreated(IncidentCreatedEvent event) {
        aiClassificationService.classifyIncident(event.incidentId());
        incidentEmbeddingService.embedIncidentIfNeeded(event.incidentId());
    }
}
