package com.kit.incident.repository;

import com.kit.incident.domain.entity.KnowledgeChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface KnowledgeChunkRepository extends JpaRepository<KnowledgeChunk, UUID> {
    List<KnowledgeChunk> findBySourceIdOrderByChunkIndexAsc(UUID sourceId);
    void deleteBySourceId(UUID sourceId);
}
