package com.kit.incident.knowledge.dto;

import com.kit.incident.domain.entity.KnowledgeSource;
import com.kit.incident.domain.enums.KnowledgeIngestionStatus;
import com.kit.incident.domain.enums.KnowledgeSourceType;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeSourceResponse(
        UUID id,
        String title,
        KnowledgeSourceType sourceType,
        String fileName,
        KnowledgeIngestionStatus ingestionStatus,
        String errorMessage,
        long chunkCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static KnowledgeSourceResponse from(KnowledgeSource source, long chunkCount) {
        return new KnowledgeSourceResponse(
                source.getId(),
                source.getTitle(),
                source.getSourceType(),
                source.getFileName(),
                source.getIngestionStatus(),
                source.getErrorMessage(),
                chunkCount,
                source.getCreatedAt(),
                source.getUpdatedAt()
        );
    }
}
