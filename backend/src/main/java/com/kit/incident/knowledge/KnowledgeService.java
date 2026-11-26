package com.kit.incident.knowledge;

import com.kit.incident.ai.VectorUtils;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.KnowledgeChunk;
import com.kit.incident.domain.entity.KnowledgeSource;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.KnowledgeIngestionStatus;
import com.kit.incident.domain.enums.KnowledgeSourceType;
import com.kit.incident.incident.AuditService;
import com.kit.incident.incident.dto.PageResponse;
import com.kit.incident.knowledge.dto.KnowledgeSourceResponse;
import com.kit.incident.repository.KnowledgeChunkRepository;
import com.kit.incident.repository.KnowledgeSourceRepository;
import com.kit.incident.repository.UserRepository;
import com.kit.incident.security.CustomUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);

    private final KnowledgeSourceRepository sourceRepository;
    private final KnowledgeChunkRepository chunkRepository;
    private final UserRepository userRepository;
    private final DocumentTextExtractor textExtractor;
    private final TextChunker textChunker;
    private final EmbeddingModel embeddingModel;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;
    private final int expectedDimension;

    public KnowledgeService(KnowledgeSourceRepository sourceRepository,
                            KnowledgeChunkRepository chunkRepository,
                            UserRepository userRepository,
                            DocumentTextExtractor textExtractor,
                            TextChunker textChunker,
                            EmbeddingModel embeddingModel,
                            JdbcTemplate jdbcTemplate,
                            AuditService auditService,
                            @Value("${app.embedding.dimension:768}") int expectedDimension) {
        this.sourceRepository = sourceRepository;
        this.chunkRepository = chunkRepository;
        this.userRepository = userRepository;
        this.textExtractor = textExtractor;
        this.textChunker = textChunker;
        this.embeddingModel = embeddingModel;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
        this.expectedDimension = expectedDimension;
    }

    @Transactional
    public KnowledgeSourceResponse uploadAndIndex(MultipartFile file, String titleOverride, CustomUserDetails principal) {
        KnowledgeSourceType type = textExtractor.resolveType(file);
        String text = textExtractor.extractText(file, type);
        User uploader = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        String fileName = file.getOriginalFilename();
        String title = (titleOverride != null && !titleOverride.isBlank())
                ? titleOverride.trim()
                : (fileName != null ? fileName : "Untitled Knowledge Source");

        KnowledgeSource source = new KnowledgeSource();
        source.setTitle(title);
        source.setSourceType(type);
        source.setFileName(fileName);
        source.setIngestionStatus(KnowledgeIngestionStatus.PENDING);
        source.setUploadedBy(uploader);
        source = sourceRepository.save(source);

        indexTextChunks(source, text);

        auditService.record(uploader, "KNOWLEDGE_SOURCE", source.getId(), "KNOWLEDGE_UPLOADED", Map.of(
                "title", source.getTitle(),
                "type", source.getSourceType().name(),
                "status", source.getIngestionStatus().name()
        ));

        long count = chunkRepository.findBySourceIdOrderByChunkIndexAsc(source.getId()).size();
        return KnowledgeSourceResponse.from(source, count);
    }

    @Transactional
    public void indexTextChunks(KnowledgeSource source, String fullText) {
        chunkRepository.deleteBySourceId(source.getId());
        chunkRepository.flush();

        List<String> parts = textChunker.chunk(fullText);
        if (parts.isEmpty()) {
            source.setIngestionStatus(KnowledgeIngestionStatus.FAILED);
            source.setErrorMessage("No chunks generated from text");
            sourceRepository.save(source);
            return;
        }

        try {
            for (int i = 0; i < parts.size(); i++) {
                String chunkText = parts.get(i);
                float[] vector = embeddingModel.embed(chunkText);
                VectorUtils.validateDimension(vector, expectedDimension);
                String pgVector = VectorUtils.toPgVectorLiteral(vector);

                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setSource(source);
                chunk.setChunkIndex(i);
                chunk.setContent(chunkText);
                chunk.setMetadata(Map.of(
                        "sourceId", source.getId().toString(),
                        "title", source.getTitle(),
                        "type", source.getSourceType().name(),
                        "chunkIndex", i
                ));
                chunk = chunkRepository.saveAndFlush(chunk);

                jdbcTemplate.update(
                        "UPDATE knowledge_chunks SET embedding = ?::vector WHERE id = ?",
                        pgVector, chunk.getId()
                );
            }
            source.setIngestionStatus(KnowledgeIngestionStatus.INDEXED);
            source.setErrorMessage(null);
            sourceRepository.save(source);
        } catch (Exception ex) {
            log.warn("Failed to index knowledge source {}: {}", source.getId(), ex.getMessage());
            source.setIngestionStatus(KnowledgeIngestionStatus.FAILED);
            source.setErrorMessage(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
            sourceRepository.save(source);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<KnowledgeSourceResponse> listSources(Pageable pageable) {
        Page<KnowledgeSourceResponse> page = sourceRepository.findAll(pageable).map(s -> {
            long count = chunkRepository.findBySourceIdOrderByChunkIndexAsc(s.getId()).size();
            return KnowledgeSourceResponse.from(s, count);
        });
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public KnowledgeSourceResponse getSource(UUID id) {
        KnowledgeSource source = sourceRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Knowledge source not found"));
        long count = chunkRepository.findBySourceIdOrderByChunkIndexAsc(id).size();
        return KnowledgeSourceResponse.from(source, count);
    }

    @Transactional
    public void deleteSource(UUID id, CustomUserDetails principal) {
        KnowledgeSource source = sourceRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Knowledge source not found"));
        User actor = userRepository.findById(principal.getId()).orElse(null);
        chunkRepository.deleteBySourceId(id);
        sourceRepository.delete(source);

        auditService.record(actor, "KNOWLEDGE_SOURCE", id, "KNOWLEDGE_DELETED", Map.of(
                "title", source.getTitle()
        ));
    }

    @Transactional
    public void indexApprovedResolution(Incident incident, User reviewer) {
        KnowledgeSource source = sourceRepository
                .findByIncidentIdAndSourceType(incident.getId(), KnowledgeSourceType.RESOLVED_INCIDENT)
                .orElseGet(() -> {
                    KnowledgeSource ks = new KnowledgeSource();
                    ks.setIncident(incident);
                    ks.setSourceType(KnowledgeSourceType.RESOLVED_INCIDENT);
                    return ks;
                });

        source.setTitle("Approved Resolution (" + incident.getReferenceCode() + "): " + incident.getTitle());
        source.setIngestionStatus(KnowledgeIngestionStatus.PENDING);
        source.setUploadedBy(reviewer);
        source = sourceRepository.save(source);

        StringBuilder content = new StringBuilder();
        content.append("Incident: ").append(incident.getTitle()).append("\n");
        content.append("Description: ").append(incident.getDescription()).append("\n");
        if (incident.getCategory() != null) {
            content.append("Category: ").append(incident.getCategory()).append("\n");
        }
        if (incident.getAffectedService() != null) {
            content.append("Affected Service: ").append(incident.getAffectedService()).append("\n");
        }
        content.append("Approved Resolution Notes: ").append(incident.getResolutionNotes());

        indexTextChunks(source, content.toString());
    }

    @Transactional
    public void removeResolvedIncidentKnowledge(UUID incidentId) {
        sourceRepository.findByIncidentIdAndSourceType(incidentId, KnowledgeSourceType.RESOLVED_INCIDENT)
                .ifPresent(source -> {
                    chunkRepository.deleteBySourceId(source.getId());
                    sourceRepository.delete(source);
                });
    }
}
