package com.kit.incident;

import com.kit.incident.domain.entity.*;
import com.kit.incident.domain.enums.*;
import com.kit.incident.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class SchemaAndRepositoryTests {

    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private IncidentCommentRepository commentRepository;
    @Autowired private SlaPolicyRepository slaPolicyRepository;
    @Autowired private IncidentSlaRecordRepository slaRecordRepository;
    @Autowired private AiSuggestionRepository aiSuggestionRepository;
    @Autowired private KnowledgeSourceRepository knowledgeSourceRepository;
    @Autowired private KnowledgeChunkRepository knowledgeChunkRepository;

    @Test
    void persistsCoreEntitiesAndJsonbAgainstPostgres() {
        Team team = new Team();
        team.setName("Platform Support " + System.nanoTime());
        team.setDescription("Core infrastructure support");
        team = teamRepository.save(team);

        User reporter = new User();
        reporter.setEmail("emp-" + System.nanoTime() + "@example.com");
        reporter.setFullName("Test Employee");
        reporter.setPasswordHash("$2a$10$dummyhashfordbtestonly");
        reporter.setRole(Role.EMPLOYEE);
        reporter.setTeam(team);
        reporter = userRepository.save(reporter);

        Incident incident = new Incident();
        incident.setReferenceCode("INC-" + System.nanoTime());
        incident.setTitle("Payment API returning HTTP 500");
        incident.setDescription("Checkout fails after deployment");
        incident.setStatus(IncidentStatus.NEW);
        incident.setPriority(IncidentPriority.P1);
        incident.setSeverity(IncidentSeverity.HIGH);
        incident.setReporter(reporter);
        incident = incidentRepository.save(incident);

        IncidentComment comment = new IncidentComment();
        comment.setIncident(incident);
        comment.setAuthor(reporter);
        comment.setBody("Users cannot complete checkout.");
        commentRepository.save(comment);

        SlaPolicy policy = slaPolicyRepository.findByPriority(IncidentPriority.P1)
                .orElseThrow(() -> new IllegalStateException("Default P1 SLA policy not seeded"));

        IncidentSlaRecord slaRecord = new IncidentSlaRecord();
        slaRecord.setIncident(incident);
        slaRecord.setSlaPolicy(policy);
        Instant now = Instant.now();
        slaRecord.setResponseDueAt(now.plus(15, ChronoUnit.MINUTES));
        slaRecord.setResolutionDueAt(now.plus(120, ChronoUnit.MINUTES));
        slaRecord.setStatus(SlaStatus.ON_TRACK);
        slaRecordRepository.save(slaRecord);

        AiSuggestion suggestion = new AiSuggestion();
        suggestion.setIncident(incident);
        suggestion.setSuggestionType(AiSuggestionType.CLASSIFICATION);
        suggestion.setModelName("test-model");
        suggestion.setPayload(Map.of("category", "PAYMENT", "confidence", 0.92));
        suggestion.setStatus(AiSuggestionStatus.PENDING);
        aiSuggestionRepository.save(suggestion);

        KnowledgeSource source = new KnowledgeSource();
        source.setTitle("Payment Runbook");
        source.setSourceType(KnowledgeSourceType.MARKDOWN);
        source.setIngestionStatus(KnowledgeIngestionStatus.PENDING);
        source = knowledgeSourceRepository.save(source);

        KnowledgeChunk chunk = new KnowledgeChunk();
        chunk.setSource(source);
        chunk.setChunkIndex(0);
        chunk.setContent("Check payment-service logs for 500 errors.");
        chunk.setMetadata(Map.of("section", "triage"));
        knowledgeChunkRepository.save(chunk);

        assertThat(incident.getId()).isNotNull();
        assertThat(commentRepository.findByIncidentIdOrderByCreatedAtAsc(incident.getId())).hasSize(1);
        assertThat(aiSuggestionRepository.findByIncidentIdOrderByCreatedAtDesc(incident.getId())).hasSize(1);
        assertThat(knowledgeChunkRepository.findBySourceIdOrderByChunkIndexAsc(source.getId())).hasSize(1);
    }
}
