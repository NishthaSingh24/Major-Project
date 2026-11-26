package com.kit.incident;

import com.kit.incident.ai.IncidentCategory;
import com.kit.incident.ai.RuleBasedIncidentClassifier;
import com.kit.incident.ai.VectorUtils;
import com.kit.incident.domain.entity.Incident;
import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import com.kit.incident.domain.enums.IncidentStatus;
import com.kit.incident.incident.IncidentStateMachine;
import com.kit.incident.knowledge.TextChunker;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnitRulesTests {

    private final IncidentStateMachine stateMachine = new IncidentStateMachine();
    private final RuleBasedIncidentClassifier fallbackClassifier = new RuleBasedIncidentClassifier();

    @Test
    void stateMachineAllowsOnlyDocumentedTransitions() {
        stateMachine.validateTransition(IncidentStatus.NEW, IncidentStatus.ASSIGNED);
        stateMachine.validateTransition(IncidentStatus.ASSIGNED, IncidentStatus.IN_PROGRESS);
        stateMachine.validateTransition(IncidentStatus.IN_PROGRESS, IncidentStatus.ESCALATED);
        stateMachine.validateTransition(IncidentStatus.IN_PROGRESS, IncidentStatus.RESOLVED);
        stateMachine.validateTransition(IncidentStatus.RESOLVED, IncidentStatus.IN_PROGRESS);
        stateMachine.validateTransition(IncidentStatus.RESOLVED, IncidentStatus.CLOSED);

        assertThatThrownBy(() -> stateMachine.validateTransition(IncidentStatus.NEW, IncidentStatus.CLOSED))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> stateMachine.validateTransition(IncidentStatus.CLOSED, IncidentStatus.IN_PROGRESS))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void ruleBasedClassifierDetectsCategoriesAndPriorities() {
        Incident dbInc = new Incident();
        dbInc.setTitle("PostgreSQL connection pool deadlock");
        dbInc.setDescription("HikariPool timeout on database");
        var dbOut = fallbackClassifier.classify(dbInc);
        assertThat(dbOut.category()).isEqualTo(IncidentCategory.DATABASE);
        assertThat(dbOut.priority()).isEqualTo(IncidentPriority.P2);

        Incident payInc = new Incident();
        payInc.setTitle("Payment checkout outage");
        payInc.setDescription("HTTP 500 for all users");
        var payOut = fallbackClassifier.classify(payInc);
        assertThat(payOut.category()).isEqualTo(IncidentCategory.APPLICATION);
        assertThat(payOut.severity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(payOut.priority()).isEqualTo(IncidentPriority.P1);
    }

    @Test
    void textChunkerSplitsLongTextWithOverlap() {
        TextChunker chunker = new TextChunker(50, 10);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 120; i++) {
            sb.append("word").append(i).append(' ');
        }
        List<String> chunks = chunker.chunk(sb.toString());
        assertThat(chunks).hasSize(3);
        assertThat(chunks.get(0)).contains("word49");
        assertThat(chunks.get(1)).contains("word40");
    }

    @Test
    void vectorUtilsValidatesDimensionAndFormatsLiteral() {
        float[] vec = new float[]{0.5f, 0.25f};
        VectorUtils.validateDimension(vec, 2);
        assertThat(VectorUtils.toPgVectorLiteral(vec)).isEqualTo("[0.5,0.25]");
        assertThat(VectorUtils.sha256Hex("abc")).hasSize(64);
        assertThatThrownBy(() -> VectorUtils.validateDimension(vec, 768))
                .isInstanceOf(IllegalStateException.class);
    }
}
