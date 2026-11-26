package com.kit.incident.ai;

import com.kit.incident.ai.dto.SimilarIncidentResponse;
import com.kit.incident.ai.dto.SimilarSearchResponse;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.repository.IncidentRepository;
import com.kit.incident.repository.UserRepository;
import com.kit.incident.security.CustomUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class IncidentEmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(IncidentEmbeddingService.class);

    private final EmbeddingModel embeddingModel;
    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;
    private final String embeddingModelName;
    private final int expectedDimension;

    public IncidentEmbeddingService(EmbeddingModel embeddingModel,
                                    IncidentRepository incidentRepository,
                                    UserRepository userRepository,
                                    JdbcTemplate jdbcTemplate,
                                    @Value("${spring.ai.ollama.embedding.options.model:nomic-embed-text}") String embeddingModelName,
                                    @Value("${app.embedding.dimension:768}") int expectedDimension) {
        this.embeddingModel = embeddingModel;
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.embeddingModelName = embeddingModelName;
        this.expectedDimension = expectedDimension;
    }

    @Transactional
    public boolean embedIncidentIfNeeded(UUID incidentId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));

        String canonicalText = buildIncidentEmbeddingText(incident);
        String contentHash = VectorUtils.sha256Hex(canonicalText);

        List<String> existingHashes = jdbcTemplate.queryForList(
                "SELECT content_hash FROM incident_embeddings WHERE incident_id = ? AND model_name = ?",
                String.class, incidentId, embeddingModelName
        );
        if (!existingHashes.isEmpty() && contentHash.equals(existingHashes.get(0))) {
            return false;
        }

        try {
            float[] vector = embeddingModel.embed(canonicalText);
            VectorUtils.validateDimension(vector, expectedDimension);
            String pgVector = VectorUtils.toPgVectorLiteral(vector);

            jdbcTemplate.update("""
                    INSERT INTO incident_embeddings (incident_id, model_name, content_hash, embedding, updated_at)
                    VALUES (?, ?, ?, ?::vector, now())
                    ON CONFLICT (incident_id) DO UPDATE
                    SET model_name = EXCLUDED.model_name,
                        content_hash = EXCLUDED.content_hash,
                        embedding = EXCLUDED.embedding,
                        updated_at = now()
                    """,
                    incidentId, embeddingModelName, contentHash, pgVector
            );
            return true;
        } catch (IllegalStateException dimEx) {
            throw dimEx;
        } catch (Exception ex) {
            log.warn("Embedding generation unavailable for incident {}: {}", incident.getReferenceCode(), ex.getMessage());
            return false;
        }
    }

    @Transactional(readOnly = true)
    public SimilarSearchResponse searchSimilarByQuery(String query,
                                                      int topK,
                                                      double threshold,
                                                      UUID excludeIncidentId,
                                                      CustomUserDetails principal) {
        if (query == null || query.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Query text is required");
        }
        int safeTopK = Math.max(1, Math.min(topK, 20));
        double safeThreshold = Math.max(0.0, Math.min(threshold, 1.0));

        User actor = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        float[] queryVector;
        try {
            queryVector = embeddingModel.embed(query.trim());
            VectorUtils.validateDimension(queryVector, expectedDimension);
        } catch (IllegalStateException dimEx) {
            throw dimEx;
        } catch (Exception ex) {
            log.warn("Embedding service unavailable for similarity query: {}", ex.getMessage());
            return new SimilarSearchResponse(
                    query,
                    false,
                    "Embedding service is currently unavailable. Please try again later or use keyword filters.",
                    List.of()
            );
        }

        String pgVector = VectorUtils.toPgVectorLiteral(queryVector);
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                SELECT i.id, i.reference_code, i.title, i.status, i.priority,
                       (1 - (ie.embedding <=> ?::vector)) AS similarity
                FROM incident_embeddings ie
                JOIN incidents i ON i.id = ie.incident_id
                WHERE (1 - (ie.embedding <=> ?::vector)) >= ?
                """);
        params.add(pgVector);
        params.add(pgVector);
        params.add(safeThreshold);

        if (excludeIncidentId != null) {
            sql.append(" AND i.id <> ? ");
            params.add(excludeIncidentId);
        }

        appendRoleVisibilityFilter(actor, sql, params);

        sql.append(" ORDER BY similarity DESC LIMIT ? ");
        params.add(safeTopK);

        List<SimilarIncidentResponse> results = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            double sim = rs.getDouble("similarity");
            String reason = String.format(Locale.ROOT,
                    "Possible semantic match based on title/description similarity (score %.2f).", sim);
            return new SimilarIncidentResponse(
                    UUID.fromString(rs.getString("id")),
                    rs.getString("reference_code"),
                    rs.getString("title"),
                    rs.getString("status"),
                    rs.getString("priority"),
                    Math.round(sim * 10000.0) / 10000.0,
                    reason
            );
        }, params.toArray());

        return new SimilarSearchResponse(
                query,
                true,
                results.isEmpty() ? "No similar incidents met the similarity threshold." : "Found " + results.size() + " candidate match(es).",
                results
        );
    }

    @Transactional
    public SimilarSearchResponse findSimilarForIncident(UUID incidentId,
                                                        int topK,
                                                        double threshold,
                                                        CustomUserDetails principal) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        embedIncidentIfNeeded(incidentId);
        return searchSimilarByQuery(buildIncidentEmbeddingText(incident), topK, threshold, incidentId, principal);
    }

    private void appendRoleVisibilityFilter(User actor, StringBuilder sql, List<Object> params) {
        if (actor.getRole() == Role.EMPLOYEE) {
            sql.append(" AND i.reporter_id = ? ");
            params.add(actor.getId());
        } else if (actor.getRole() == Role.SUPPORT_AGENT) {
            if (actor.getTeam() != null) {
                sql.append(" AND (i.assigned_agent_id = ? OR i.assigned_team_id = ?) ");
                params.add(actor.getId());
                params.add(actor.getTeam().getId());
            } else {
                sql.append(" AND i.assigned_agent_id = ? ");
                params.add(actor.getId());
            }
        }
    }

    String buildIncidentEmbeddingText(Incident incident) {
        StringBuilder sb = new StringBuilder();
        sb.append(incident.getTitle());
        sb.append("\n").append(incident.getDescription());
        if (incident.getCategory() != null && !incident.getCategory().isBlank()) {
            sb.append("\nCategory: ").append(incident.getCategory());
        }
        if (incident.getAffectedService() != null && !incident.getAffectedService().isBlank()) {
            sb.append("\nService: ").append(incident.getAffectedService());
        }
        return sb.toString();
    }
}
